package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import com.x.xdk.XApiException;
import com.x.xdk.clients.UsersClient.GetPostsOptions;
import com.x.xdk.models.Schemas;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.application.answering.port.in.Operations;
import zone.ancap.mechamises.application.answering.port.out.ReadingAllowance;
import zone.ancap.mechamises.application.answering.port.out.ReplyPublisher;
import zone.ancap.mechamises.application.answering.service.PostingRefusedException;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;
import zone.ancap.mechamises.application.audit.port.out.Expenses;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.Reply;
import zone.ancap.mechamises.domain.answering.ReplyText;
import zone.ancap.mechamises.domain.audit.Category;
import zone.ancap.mechamises.domain.audit.Expense;
import zone.ancap.mechamises.infrastructure.answering.config.XPrices;

/** Posts replies with X's official Java SDK, and records what that costs. */
public class XReplies implements ReplyPublisher {

    private static final int TOO_MANY_REQUESTS = 429;

    private record Cursor(String token, int pageSize, Reply candidate) {}

    private static final List<String> FIELDS = List.of("created_at", "referenced_posts");

    private final XAccess x;
    private final Reservations reservations;
    private final Expenses expenses;
    private final Clock clock;
    private final Jdbi db;
    private final ReadingAllowance budget;
    private final Operations ops;

    public XReplies(
            XAccess x,
            Reservations reservations,
            Expenses expenses,
            Clock clock,
            Jdbi db,
            ReadingAllowance budget,
            Operations ops) {
        this.ops = ops;
        this.x = x;
        this.reservations = reservations;
        this.expenses = expenses;
        this.clock = clock;
        this.db = db;
        this.budget = budget;
    }

    @Override
    public Reply publish(PostId mention, ReplyText text) {
        if (ops.current().stopped() || !budget.mayRead()) throw new PostingRefusedException("X budget exhausted", null);
        return reservations.x(XPrices::reply, p -> send(mention, text, p));
    }

    private Reply send(PostId mention, ReplyText text, XPrices prices) {
        var post = new Schemas.CreatePostsRequest()
                .text(text.value())
                .reply(new Schemas.CreatePostsReply().inReplyToTweetId(mention.value()));
        Schemas.CreatePostsResponse response;
        try {
            response = x.request(client -> client.posts().create(post));
        } catch (ServiceUnavailableException e) {
            throw e.getCause() instanceof XApiException problem && isRefusal(problem)
                    ? new PostingRefusedException(reasonFor(problem), problem)
                    : e;
        }
        recordCost(Category.X_REPLIES, prices.reply());
        if (response.getData() == null) {
            throw new ServiceUnavailableException("X (it did not confirm the reply)", null);
        }
        return new Reply(new PostId(response.getData().getId()), clock.instant());
    }

    @Override
    public Optional<Reply> findReplyTo(PostId mention, ReplyText expected) {
        String account = x.account().id();
        var cursor = resume(account, mention);
        for (int page = 0; page < ops.current().checkPages() && !ops.current().stopped() && budget.mayRead(); page++) {
            var result = readPage(account, mention, cursor.token(), cursor.pageSize());
            var candidate = matchingReply(result, mention, expected, cursor.candidate());
            var token = result.getMeta() == null ? null : result.getMeta().getNextToken();
            if (token == null) {
                clear(account, mention);
                return Optional.ofNullable(candidate);
            }
            cursor = new Cursor(token, cursor.pageSize(), candidate);
            save(account, mention, cursor);
        }
        throw new ServiceUnavailableException("X (reply check incomplete)", null);
    }

    private Cursor resume(String account, PostId mention) {
        return db.withHandle(h -> h.createQuery(
                        "SELECT next_token,page_size,candidate_id,candidate_time FROM reply_check WHERE x_account_id=? AND mention_id=?")
                .bind(0, account)
                .bind(1, mention.value())
                .map((row, ctx) -> new Cursor(
                        row.getString(1),
                        row.getInt(2),
                        row.getString(3) == null
                                ? null
                                : new Reply(new PostId(row.getString(3)), Instant.parse(row.getString(4)))))
                .findOne()
                .orElseGet(
                        () -> new Cursor(null, new JdbiReplyChecks(db).current().pageSize(), null)));
    }

    private void save(String account, PostId mention, Cursor cursor) {
        var candidate = cursor.candidate();
        db.useHandle(h -> h.execute(
                "INSERT OR REPLACE INTO reply_check (x_account_id,mention_id,next_token,page_size,candidate_id,candidate_time) VALUES (?,?,?,?,?,?)",
                account,
                mention.value(),
                cursor.token(),
                cursor.pageSize(),
                candidate == null ? null : candidate.id().value(),
                candidate == null ? null : candidate.postedAt().toString()));
    }

    private void clear(String account, PostId mention) {
        db.useHandle(h ->
                h.execute("DELETE FROM reply_check WHERE x_account_id=? AND mention_id=?", account, mention.value()));
    }

    private Schemas.GetUsersPostsResponse readPage(String account, PostId mention, String token, int pageSize) {
        var options = new GetPostsOptions()
                .sinceId(mention.value())
                .maxResults(pageSize)
                .postFields(FIELDS);
        if (token != null) options.paginationToken(token);
        try {
            return reservations.x(p -> p.ownRead().multiply(BigDecimal.valueOf(pageSize)), p -> {
                var page = x.request(client -> client.users().getPosts(account, options));
                int count = page.getData() == null ? 0 : page.getData().size();
                recordCost(Category.X_OWN_POSTS, p.ownRead().multiply(BigDecimal.valueOf(count)));
                return page;
            });
        } catch (ServiceUnavailableException ex) {
            if (ex.getCause() instanceof XApiException problem && problem.getStatusCode() == 400)
                clear(account, mention);
            throw ex;
        }
    }

    private Reply matchingReply(
            Schemas.GetUsersPostsResponse response, PostId mention, ReplyText expected, Reply candidate) {
        if (response.getErrors() != null && !response.getErrors().isEmpty())
            throw new ServiceUnavailableException("X (partial reply page)", null);
        List<Schemas.Post> posts = response.getData() == null ? List.of() : response.getData();

        for (var post : posts) {
            if (!XPosts.isReplyTo(post, mention.value())) continue;
            candidate = verifyCandidate(post, expected, candidate);
        }
        return candidate;
    }

    private static Reply verifyCandidate(Schemas.Post post, ReplyText expected, Reply candidate) {
        if (!expected.value().equals(post.getText()))
            throw new ServiceUnavailableException("X (different reply already exists)", null);
        var found = new Reply(new PostId(post.getId()), Instant.parse(post.getCreatedAt()));
        if (candidate != null && !candidate.equals(found))
            throw new ServiceUnavailableException("X (multiple matching replies)", null);
        return found;
    }

    /** Anything else than a clear no leaves open whether the reply was posted. */
    private static boolean isRefusal(XApiException problem) {
        int status = problem.getStatusCode();
        return status >= 400 && status < 500 && status != TOO_MANY_REQUESTS;
    }

    private static String reasonFor(XApiException problem) {
        String detail = problem.getErrorData() == null
                ? ""
                : problem.getErrorData().path("detail").asText();
        return detail.isEmpty() ? "Status " + problem.getStatusCode() : detail;
    }

    boolean originalExists(PostId mention) {
        if (!budget.mayRead() || ops.current().stopped()) throw new PostingRefusedException("Posting paused", null);
        return reservations.x(XPrices::otherPost, prices -> {
            var response = x.request(c -> c.posts().getById(mention.value()));
            recordCost(Category.X_PARENT_POSTS, prices.otherPost());
            return response.getData() != null
                    && mention.value().equals(response.getData().getId());
        });
    }

    private void recordCost(Category category, BigDecimal usd) {
        if (usd.signum() > 0) {
            expenses.record(new Expense(category, usd, clock.instant()));
        }
    }
}
