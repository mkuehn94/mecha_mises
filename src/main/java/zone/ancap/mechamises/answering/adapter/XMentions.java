package zone.ancap.mechamises.answering.adapter;

import com.x.xdk.XApiException;
import com.x.xdk.XClient;
import com.x.xdk.clients.UsersClient.GetMentionsOptions;
import com.x.xdk.models.Schemas;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.util.HtmlUtils;
import zone.ancap.mechamises.answering.application.MentionSource;
import zone.ancap.mechamises.answering.application.ServiceUnavailableException;
import zone.ancap.mechamises.answering.domain.AuthorId;
import zone.ancap.mechamises.answering.domain.Language;
import zone.ancap.mechamises.answering.domain.Mention;
import zone.ancap.mechamises.answering.domain.ParentPost;
import zone.ancap.mechamises.answering.domain.PostId;
import zone.ancap.mechamises.answering.domain.PostText;
import zone.ancap.mechamises.audit.application.Expenses;
import zone.ancap.mechamises.audit.domain.Category;
import zone.ancap.mechamises.audit.domain.Expense;
import zone.ancap.mechamises.xaccount.application.Connections;
import zone.ancap.mechamises.xaccount.application.CurrentAccess;
import zone.ancap.mechamises.xaccount.application.NotConnectedException;
import zone.ancap.mechamises.xaccount.application.XRefusedException;
import zone.ancap.mechamises.xaccount.application.XUnavailableException;
import zone.ancap.mechamises.xaccount.domain.XAccount;

/** Reads the mentions of the connected account with X's official Java SDK, and records what that costs. */
class XMentions implements MentionSource {

    private static final Logger log = LoggerFactory.getLogger(XMentions.class);

    /** The most X hands out at once. More than that can only pile up during a long outage or an attack. */
    private static final int MOST_MENTIONS = 100;

    private static final List<String> FIELDS =
            List.of("author_id", "display_text_range", "lang", "note_post", "referenced_posts");
    private static final List<String> WITH_REFERENCED_POSTS = List.of("referenced_posts");
    private static final String PARENT = "replied_to";
    private static final Pattern LEADING_TAGS = Pattern.compile("^(?:@\\w+\\s*)*");

    private final URI apiUrl;
    private final XPrices prices;
    private final Connections connections;
    private final CurrentAccess access;
    private final Expenses expenses;
    private final Clock clock;

    XMentions(
            URI apiUrl, XPrices prices, Connections connections, CurrentAccess access, Expenses expenses, Clock clock) {
        this.apiUrl = apiUrl;
        this.prices = prices;
        this.connections = connections;
        this.access = access;
        this.expenses = expenses;
        this.clock = clock;
    }

    @Override
    public boolean isConnected() {
        return connections.account().isPresent();
    }

    @Override
    public List<Mention> newerThan(Optional<PostId> newestKnown) {
        XAccount account = connections.account().orElseThrow(NotConnectedException::new);
        Schemas.GetUsersMentionsResponse response = request(account, optionsFor(newestKnown));
        List<Schemas.Post> posts = orEmpty(response.getData());
        List<Schemas.Post> referencedPosts = response.getIncludes() == null
                ? List.of()
                : orEmpty(response.getIncludes().getPosts());
        recordCost(Category.X_MENTIONS, prices.mention(), posts.size());
        recordCost(Category.X_PARENT_POSTS, prices.otherPost(), referencedPosts.size());
        if (response.getMeta() != null && response.getMeta().getNextToken() != null) {
            log.warn(
                    "There are more than {} new mentions. Only the newest are read, older ones are skipped",
                    MOST_MENTIONS);
        }
        return posts.stream()
                .map(post -> toMention(post, referencedPosts, account))
                .toList();
    }

    private GetMentionsOptions optionsFor(Optional<PostId> newestKnown) {
        GetMentionsOptions options = new GetMentionsOptions()
                .maxResults(MOST_MENTIONS)
                .postFields(FIELDS)
                .expansions(WITH_REFERENCED_POSTS);
        return newestKnown
                .map(newest -> options.sinceId(newest.value()))
                .orElseGet(() -> options.startTime(startOfConnection()));
    }

    private String startOfConnection() {
        Instant start = connections.connectedSince().orElseThrow(NotConnectedException::new);
        return start.truncatedTo(ChronoUnit.SECONDS).toString();
    }

    private Schemas.GetUsersMentionsResponse request(XAccount account, GetMentionsOptions options) {
        try (XClient client = XClient.builder()
                .baseUrl(apiUrl.toString())
                .accessToken(access.token())
                // When and whether to try again is decided in one place, by the polling.
                .retry(false)
                .build()) {
            return client.users().getMentions(account.id(), options);
        } catch (XApiException | XRefusedException | XUnavailableException e) {
            throw new ServiceUnavailableException("X", e);
        }
    }

    private void recordCost(Category category, BigDecimal price, int count) {
        if (count > 0) {
            expenses.record(new Expense(category, price.multiply(BigDecimal.valueOf(count)), clock.instant()));
        }
    }

    private static Mention toMention(Schemas.Post post, List<Schemas.Post> referencedPosts, XAccount bot) {
        return new Mention(
                new PostId(post.getId()),
                new AuthorId(post.getAuthorId()),
                textOf(post),
                "de".equals(post.getLang()) ? Language.GERMAN : Language.ENGLISH,
                parentOf(post, referencedPosts),
                isTagged(bot, visibleTextOf(post)));
    }

    private static boolean isTagged(XAccount bot, String text) {
        return Pattern.compile("@" + Pattern.quote(bot.username()) + "(?!\\w)", Pattern.CASE_INSENSITIVE)
                .matcher(text)
                .find();
    }

    /** Leaves out the tags X puts in front of a reply by itself. X hides them and says where the visible text starts. */
    private static String visibleTextOf(Schemas.Post post) {
        String text = rawTextOf(post);
        List<Long> visibleRange = orEmpty(post.getDisplayTextRange());
        if (!visibleRange.isEmpty()) {
            int length = text.codePointCount(0, text.length());
            int start = Math.min(visibleRange.getFirst().intValue(), length);
            return text.substring(text.offsetByCodePoints(0, start));
        }
        boolean isReply =
                orEmpty(post.getReferencedPosts()).stream().anyMatch(reference -> PARENT.equals(reference.getType()));
        if (!isReply) {
            return text;
        }
        log.warn(
                "X did not say where the visible text of {} starts. Tags at its start count as added by X",
                post.getId());
        return LEADING_TAGS.matcher(text).replaceFirst("");
    }

    /** Finds the post the mention replies to. It is missing if it was deleted or is private. */
    private static Optional<ParentPost> parentOf(Schemas.Post post, List<Schemas.Post> referencedPosts) {
        return orEmpty(post.getReferencedPosts()).stream()
                .filter(reference -> PARENT.equals(reference.getType()))
                .flatMap(reference -> referencedPosts.stream()
                        .filter(candidate -> Objects.equals(candidate.getId(), reference.getId())))
                .findFirst()
                .map(parent -> new ParentPost(new PostId(parent.getId()), textOf(parent)));
    }

    /** X writes some characters, like &amp;, as HTML. */
    private static PostText textOf(Schemas.Post post) {
        return new PostText(HtmlUtils.htmlUnescape(rawTextOf(post)));
    }

    /** X cuts off long posts and sends their full text separately. */
    private static String rawTextOf(Schemas.Post post) {
        boolean isLong = post.getNotePost() != null && post.getNotePost().getText() != null;
        String text = isLong ? post.getNotePost().getText() : post.getText();
        return Objects.requireNonNullElse(text, "");
    }

    private static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : list;
    }
}
