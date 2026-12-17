package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import com.x.xdk.clients.UsersClient.GetMentionsOptions;
import com.x.xdk.models.Schemas;
import java.math.BigDecimal;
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
import zone.ancap.mechamises.application.audit.port.out.Expenses;
import zone.ancap.mechamises.application.xaccount.port.out.Connections;
import zone.ancap.mechamises.application.xaccount.service.NotConnectedException;
import zone.ancap.mechamises.domain.answering.AuthorId;
import zone.ancap.mechamises.domain.answering.Language;
import zone.ancap.mechamises.domain.answering.Mention;
import zone.ancap.mechamises.domain.answering.ParentPost;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.PostText;
import zone.ancap.mechamises.domain.audit.Category;
import zone.ancap.mechamises.domain.audit.Expense;
import zone.ancap.mechamises.domain.xaccount.XAccount;
import zone.ancap.mechamises.infrastructure.answering.config.XPrices;

/** Reads the mentions of the connected account with X's official Java SDK, and records what that costs. */
public class XMentions {

    private static final Logger log = LoggerFactory.getLogger(XMentions.class);

    /** The most X hands out at once. More than that can only pile up during a long outage or an attack. */
    private static final int MOST_MENTIONS = 100;

    private static final List<String> FIELDS =
            List.of("created_at", "author_id", "display_text_range", "lang", "note_post", "referenced_posts");
    private static final List<String> WITH_REFERENCED_POSTS = List.of("referenced_posts");
    private static final Pattern LEADING_TAGS = Pattern.compile("^(?:@\\w+\\s*)*");

    private final XAccess x;
    private final Reservations reservations;
    private final Connections connections;
    private final Expenses expenses;
    private final Clock clock;

    public XMentions(XAccess x, Reservations reservations, Connections connections, Expenses expenses, Clock clock) {
        this.x = x;
        this.reservations = reservations;
        this.connections = connections;
        this.expenses = expenses;
        this.clock = clock;
    }

    public boolean isConnected() {
        return x.isConnected();
    }

    record Item(Mention mention, Instant createdAt) {}

    record Page(List<Item> items, String next) {
        List<Mention> mentions() {
            return items.stream().map(Item::mention).toList();
        }
    }

    Page page(Optional<PostId> newestKnown, String token, Instant end, int size) {
        return page(newestKnown, token, end, size, null);
    }

    Page page(Optional<PostId> newestKnown, String token, Instant end, int size, String start) {
        return reservations.x(
                p -> p.ownRead().add(p.otherPost()).multiply(BigDecimal.valueOf(size)),
                p -> readPage(newestKnown, token, end, size, start, p));
    }

    private Page readPage(
            Optional<PostId> newestKnown, String token, Instant end, int size, String start, XPrices prices) {
        XAccount account = x.account();
        GetMentionsOptions options = optionsFor(newestKnown, start).maxResults(size);
        if (token != null) options.paginationToken(token);
        if (end != null) options.endTime(end.toString());
        Schemas.GetUsersMentionsResponse response =
                x.request(client -> client.users().getMentions(account.id(), options));
        List<Schemas.Post> posts = orEmpty(response.getData());
        List<Schemas.Post> referencedPosts = response.getIncludes() == null
                ? List.of()
                : orEmpty(response.getIncludes().getPosts());
        recordCost(Category.X_MENTIONS, prices.ownRead(), posts.size());
        recordCost(Category.X_PARENT_POSTS, prices.otherPost(), referencedPosts.size());
        String next = response.getMeta() == null ? null : response.getMeta().getNextToken();
        return new Page(
                posts.stream()
                        .map(post -> new Item(
                                toMention(post, referencedPosts, account),
                                post.getCreatedAt() == null ? null : Instant.parse(post.getCreatedAt())))
                        .toList(),
                next);
    }

    private GetMentionsOptions optionsFor(Optional<PostId> newestKnown, String start) {
        GetMentionsOptions options = new GetMentionsOptions()
                .maxResults(MOST_MENTIONS)
                .postFields(FIELDS)
                .expansions(WITH_REFERENCED_POSTS);
        return newestKnown
                .map(newest -> options.sinceId(newest.value()))
                .orElseGet(() -> options.startTime(start == null ? startOfConnection(24) : start));
    }

    String startOfConnection(int hours) {
        Instant start = connections.connectedSince().orElseThrow(NotConnectedException::new);
        Instant cutoff = clock.instant().minus(hours, ChronoUnit.HOURS);
        return (start.isBefore(cutoff) ? cutoff : start)
                .truncatedTo(ChronoUnit.SECONDS)
                .toString();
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
        if (XPosts.parentIdOf(post).isEmpty()) {
            return text;
        }
        log.warn(
                "X did not say where the visible text of {} starts. Tags at its start count as added by X",
                post.getId());
        return LEADING_TAGS.matcher(text).replaceFirst("");
    }

    /** Finds the post the mention replies to. It is missing if it was deleted or is private. */
    private static Optional<ParentPost> parentOf(Schemas.Post post, List<Schemas.Post> referencedPosts) {
        return XPosts.parentIdOf(post)
                .flatMap(id -> referencedPosts.stream()
                        .filter(candidate -> id.equals(candidate.getId()))
                        .findFirst())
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
