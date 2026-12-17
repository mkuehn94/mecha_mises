package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import zone.ancap.mechamises.application.admin.service.ManageKeys;
import zone.ancap.mechamises.application.answering.port.out.Drafts;
import zone.ancap.mechamises.application.answering.port.out.IgnoredMentions;
import zone.ancap.mechamises.application.answering.port.out.Inbox;
import zone.ancap.mechamises.application.answering.port.out.ReplyPublisher;
import zone.ancap.mechamises.application.answering.service.PostingRefusedException;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;
import zone.ancap.mechamises.domain.admin.ApiKey.Permission;
import zone.ancap.mechamises.domain.answering.AuthorId;
import zone.ancap.mechamises.domain.answering.Draft;
import zone.ancap.mechamises.domain.answering.DraftId;
import zone.ancap.mechamises.domain.answering.IgnoreReason;
import zone.ancap.mechamises.domain.answering.IgnoredMention;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.Mention;
import zone.ancap.mechamises.domain.answering.ParentPost;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.PostText;
import zone.ancap.mechamises.domain.answering.Reply;
import zone.ancap.mechamises.domain.answering.ReplyText;
import zone.ancap.mechamises.domain.answering.Source;

/** The operator's way from a draft in the queue to a reply on X. */
@SpringBootTest
@AutoConfigureMockMvc
class ReviewPagesTest {

    private static final PostId MENTION = new PostId("1001");
    private static final Reply REPLY = new Reply(new PostId("2002"), Instant.now());

    @Autowired
    private MockMvc mvc;

    @Autowired
    private Drafts drafts;

    @Autowired
    private Inbox inbox;

    @Autowired
    private IgnoredMentions ignoredMentions;

    @Autowired
    private Jdbi jdbi;

    @MockitoBean
    private ReplyPublisher x;

    private final Draft draft = Draft.write(
            new DraftId(UUID.randomUUID()),
            MENTION,
            new ReplyText("Rothbard calls it theft."),
            List.of(new Source("Taxation", "The passage from the wiki.")),
            Instant.now());

    @BeforeEach
    void fillTheQueue() {
        jdbi.useHandle(handle -> {
            for (String table : List.of("draft_source", "draft", "ignored_mention", "mention")) {
                handle.execute("DELETE FROM " + table);
            }
        });
        inbox.addAll(List.of(new Mention(
                MENTION,
                new AuthorId("42"),
                new PostText("@mecha_mises <script>alert(1)</script> is tax theft?"),
                Language.ENGLISH,
                Optional.of(new ParentPost(new PostId("900"), new PostText("Taxes fund roads."))),
                true)));
        drafts.save(draft);
        when(x.publish(MENTION, draft.text())).thenReturn(REPLY);
    }

    @Autowired
    private ManageKeys keys;

    @Test
    void canEditInTheBrowserAndOnlyPublishTheReviewedVersionViaApi() throws Exception {
        String path = "/drafts/" + draft.id().value();
        mvc.perform(post(path + "/edit")
                        .with(user("tester"))
                        .with(csrf())
                        .param("version", "0")
                        .param("text", "Edited reply"))
                .andExpect(flash().attribute("result", "edited"));
        show("/drafts").andExpect(content().string(containsString("Edited reply")));
        String auth = "Bearer "
                + keys.create(
                                ManageKeys.Actor.operator("tester"),
                                "Writer",
                                Set.of(Permission.PUBLISH),
                                Instant.now().plusSeconds(1200))
                        .secret();
        String key = UUID.randomUUID().toString();
        mvc.perform(post("/api/v1" + path + "/post")
                        .header("Authorization", auth)
                        .header("Idempotency-Key", key)
                        .contentType("application/json")
                        .content("{\"version\":0,\"retry\":false}"))
                .andExpect(status().isConflict());
        verify(x, never()).publish(any(), any());
        var edited = new ReplyText("Edited reply");
        when(x.publish(MENTION, edited)).thenReturn(REPLY);
        mvc.perform(post("/api/v1" + path + "/post")
                        .header("Authorization", auth)
                        .header("Idempotency-Key", key)
                        .contentType("application/json")
                        .content("{\"version\":1,\"retry\":false}"))
                .andExpect(status().isNoContent());
        verify(x).publish(MENTION, edited);
    }

    @Test
    void showsEverythingNeededToDecide() throws Exception {
        show("/drafts")
                .andExpect(content()
                        .string(allOf(
                                containsString("is tax theft?"),
                                containsString("Taxes fund roads."),
                                containsString("Rothbard calls it theft."),
                                containsString("The passage from the wiki."),
                                containsString("https://x.com/i/web/status/1001"))));
    }

    @Test
    void neverRunsWhatStrangersWrite() throws Exception {
        show("/drafts").andExpect(content().string(not(containsString("<script>"))));
    }

    @Test
    void postsADraft() throws Exception {
        press("post").andExpect(redirectedUrl("/drafts")).andExpect(flash().attribute("result", "posted"));

        verify(x).publish(MENTION, draft.text());
        show("/drafts").andExpect(content().string(not(containsString("Rothbard calls it theft."))));
        show("/drafts/finished")
                .andExpect(content()
                        .string(allOf(
                                containsString("Rothbard calls it theft."),
                                containsString("https://x.com/i/web/status/2002"),
                                containsString("tester"))));
    }

    @Test
    void deniesADraftWithoutAskingX() throws Exception {
        press("deny").andExpect(redirectedUrl("/drafts")).andExpect(flash().attribute("result", "denied"));

        verify(x, never()).publish(any(), any());
        assertThat(drafts.find(draft.id()).orElseThrow().status()).isInstanceOf(Draft.Status.Denied.class);
    }

    @Test
    void explainsWhyPostingFailedAndOffersToTryAgain() throws Exception {
        when(x.publish(any(), any())).thenThrow(new PostingRefusedException("This post was deleted.", null));
        press("post")
                .andExpect(flash().attribute("result", "refused"))
                .andExpect(flash().attribute("detail", "This post was deleted."));
        assertThat(drafts.find(draft.id()).orElseThrow().status()).isInstanceOf(Draft.Status.Pending.class);
        show("/drafts").andExpect(content().string(containsString("Save draft")));
    }

    @Test
    void warnsBeforeRetryingAnUncertainPost() throws Exception {
        when(x.publish(any(), any())).thenThrow(new ServiceUnavailableException("X", null));
        press("post").andExpect(flash().attribute("result", "unavailable"));
        show("/drafts").andExpect(content().string(containsString("duplicate")));
        when(x.retry(MENTION, draft.text())).thenCallRealMethod();
        when(x.findReplyTo(MENTION, draft.text())).thenThrow(new ServiceUnavailableException("X", null));
        press("post").andExpect(flash().attribute("result", "unavailable"));
    }

    @Test
    void saysSoWhenSomebodyElseWasFaster() throws Exception {
        press("deny");

        press("post").andExpect(flash().attribute("result", "tooLate"));

        verify(x, never()).publish(any(), any());
    }

    @Test
    void showsWhatWasIgnoredAndWhy() throws Exception {
        ignoredMentions.save(new IgnoredMention(
                MENTION, new AuthorId("42"), IgnoreReason.NO_SOURCE_FOUND, "Searched for: x", Instant.now()));

        show("/ignored")
                .andExpect(content()
                        .string(allOf(
                                containsString("is tax theft?"),
                                containsString("Searched for: x"),
                                containsString("Nothing found"))));
    }

    @Test
    void showsCostsAndLimitsOnTheOverview() throws Exception {
        show("/").andExpect(content().string(allOf(containsString("Drafts today"), containsString("1 / 50"))));
    }

    @Test
    void showsEveryPageInGermanWithoutMissingTexts() throws Exception {
        for (String page : List.of("/", "/drafts", "/drafts/finished", "/ignored", "/settings")) {
            mvc.perform(get(page).with(user("tester")).locale(Locale.GERMAN))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("Entwürfe")));
        }
        for (String result : List.of("posted", "denied", "refused", "unavailable", "tooLate")) {
            mvc.perform(get("/drafts").with(user("tester")).flashAttr("result", result))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void isOnlyForOperators() throws Exception {
        mvc.perform(get("/drafts")).andExpect(redirectedUrl("/login"));
        mvc.perform(post("/drafts/" + draft.id().value() + "/post").with(csrf()))
                .andExpect(redirectedUrl("/login"));
        verify(x, never()).publish(any(), any());
    }

    private ResultActions show(String page) throws Exception {
        return mvc.perform(get(page).with(user("tester")).locale(Locale.ENGLISH))
                .andExpect(status().isOk());
    }

    private ResultActions press(String button) throws Exception {
        return mvc.perform(post("/drafts/" + draft.id().value() + "/" + button)
                .param("requestId", UUID.randomUUID().toString())
                .param(
                        "retry",
                        Boolean.toString(
                                drafts.find(draft.id()).orElseThrow().status() instanceof Draft.Status.Approved))
                .with(user("tester"))
                .with(csrf()));
    }
}
