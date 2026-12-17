package zone.ancap.mechamises.infrastructure.answering.adapter.in;

import java.security.Principal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import zone.ancap.mechamises.application.answering.port.out.Drafts;
import zone.ancap.mechamises.application.answering.port.out.IgnoredMentions;
import zone.ancap.mechamises.application.answering.port.out.Inbox;
import zone.ancap.mechamises.application.answering.service.PostingRefusedException;
import zone.ancap.mechamises.application.answering.service.ReviewDrafts;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;
import zone.ancap.mechamises.domain.answering.Draft;
import zone.ancap.mechamises.domain.answering.Draft.Status;
import zone.ancap.mechamises.domain.answering.DraftId;
import zone.ancap.mechamises.domain.answering.IgnoredMention;
import zone.ancap.mechamises.domain.answering.IllegalDraftTransitionException;
import zone.ancap.mechamises.domain.answering.Mention;
import zone.ancap.mechamises.domain.answering.Operator;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.Reply;
import zone.ancap.mechamises.domain.answering.Review;
import zone.ancap.mechamises.domain.answering.Source;

/** Shows the operator what the bot wrote and what it ignored, and carries out decisions about drafts. */
@Controller
class ReviewController {

    private static final Logger log = LoggerFactory.getLogger(ReviewController.class);

    private static final int ENTRIES_PER_PAGE = 100;
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'").withZone(ZoneOffset.UTC);

    /** A post on X, as the templates need it. The parent is null if there is none. */
    public record Post(String id, String text, String parent) {}

    /** A draft, as the templates need it. The reviewer and the reply are null if there is none. */
    public record Entry(
            String id,
            Post mention,
            String text,
            List<Source> sources,
            String writtenAt,
            String status,
            String reviewedBy,
            String replyId) {}

    /** An ignored mention, as the template needs it. */
    public record Ignored(Post mention, String reason, String detail, String at) {}

    private final ReviewDrafts reviewDrafts;
    private final Drafts drafts;
    private final Inbox inbox;
    private final IgnoredMentions ignoredMentions;

    ReviewController(ReviewDrafts reviewDrafts, Drafts drafts, Inbox inbox, IgnoredMentions ignoredMentions) {
        this.reviewDrafts = reviewDrafts;
        this.drafts = drafts;
        this.inbox = inbox;
        this.ignoredMentions = ignoredMentions;
    }

    @GetMapping("/drafts")
    String open(Model model) {
        model.addAttribute(
                "drafts", reviewDrafts.open().stream().map(this::toEntry).toList());
        return "drafts";
    }

    @GetMapping("/drafts/finished")
    String finished(Model model) {
        model.addAttribute(
                "drafts",
                drafts.finished(ENTRIES_PER_PAGE).stream().map(this::toEntry).toList());
        return "finished";
    }

    @GetMapping("/ignored")
    String ignored(Model model) {
        model.addAttribute(
                "mentions",
                ignoredMentions.recent(ENTRIES_PER_PAGE).stream()
                        .map(this::toIgnored)
                        .toList());
        return "ignored";
    }

    @PostMapping("/drafts/{id}/post")
    String post(@PathVariable UUID id, Principal operator, RedirectAttributes redirect) {
        return decide("posted", () -> reviewDrafts.post(new DraftId(id), operatorFrom(operator)), redirect);
    }

    @PostMapping("/drafts/{id}/deny")
    String deny(@PathVariable UUID id, Principal operator, RedirectAttributes redirect) {
        return decide("denied", () -> reviewDrafts.deny(new DraftId(id), operatorFrom(operator)), redirect);
    }

    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    void unknownDraft() {}

    /** The result is the last part of the key of the message that tells the operator how it went. */
    private static String decide(String success, Runnable decision, RedirectAttributes redirect) {
        String result = success;
        try {
            decision.run();
        } catch (PostingRefusedException e) {
            log.warn("X refused a reply: {}", e.getMessage());
            redirect.addFlashAttribute("detail", e.getMessage());
            result = "refused";
        } catch (ServiceUnavailableException e) {
            log.warn("A decision could not be carried out", e);
            result = "unavailable";
        } catch (IllegalDraftTransitionException _) {
            result = "tooLate";
        }
        redirect.addFlashAttribute("result", result);
        return "redirect:/drafts";
    }

    private static Operator operatorFrom(Principal principal) {
        return new Operator(principal.getName());
    }

    private Entry toEntry(Draft draft) {
        return new Entry(
                draft.id().value().toString(),
                toPost(draft.mention()),
                draft.text().value(),
                draft.sources(),
                TIME.format(draft.writtenAt()),
                draft.status().name(),
                reviewOf(draft.status()).map(ReviewController::describe).orElse(null),
                draft.status() instanceof Status.Posted posted
                        ? posted.reply().id().value()
                        : null);
    }

    private Ignored toIgnored(IgnoredMention ignored) {
        return new Ignored(
                toPost(ignored.mention()), ignored.reason().name(), ignored.detail(), TIME.format(ignored.at()));
    }

    private Post toPost(PostId id) {
        Optional<Mention> mention = inbox.find(id);
        return new Post(
                id.value(),
                mention.map(found -> found.text().value()).orElse(""),
                mention.flatMap(Mention::parent)
                        .map(parent -> parent.text().value())
                        .orElse(null));
    }

    private static Optional<Review> reviewOf(Status status) {
        return switch (status) {
            case Status.Approved(Review approval) -> Optional.of(approval);
            case Status.Posted(Review approval, Reply _) -> Optional.of(approval);
            case Status.Denied(Review denial) -> Optional.of(denial);
            case Status.Pending(), Status.Expired(Instant _) -> Optional.empty();
        };
    }

    private static String describe(Review review) {
        return review.by().name() + ", " + TIME.format(review.at());
    }
}
