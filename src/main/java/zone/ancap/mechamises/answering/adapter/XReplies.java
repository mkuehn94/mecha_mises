package zone.ancap.mechamises.answering.adapter;

import com.x.xdk.XApiException;
import com.x.xdk.clients.UsersClient.GetPostsOptions;
import com.x.xdk.models.Schemas;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import zone.ancap.mechamises.answering.application.PostingRefusedException;
import zone.ancap.mechamises.answering.application.ReplyPublisher;
import zone.ancap.mechamises.answering.application.ServiceUnavailableException;
import zone.ancap.mechamises.answering.domain.PostId;
import zone.ancap.mechamises.answering.domain.Reply;
import zone.ancap.mechamises.answering.domain.ReplyText;
import zone.ancap.mechamises.audit.application.Expenses;
import zone.ancap.mechamises.audit.domain.Category;
import zone.ancap.mechamises.audit.domain.Expense;

/** Posts replies with X's official Java SDK, and records what that costs. */
class XReplies implements ReplyPublisher {

    private static final int TOO_MANY_REQUESTS = 429;
    private static final int MOST_POSTS = 100;
    private static final List<String> FIELDS = List.of("created_at", "referenced_posts");

    private final XAccess x;
    private final XPrices prices;
    private final Expenses expenses;
    private final Clock clock;

    XReplies(XAccess x, XPrices prices, Expenses expenses, Clock clock) {
        this.x = x;
        this.prices = prices;
        this.expenses = expenses;
        this.clock = clock;
    }

    @Override
    public Reply publish(PostId mention, ReplyText text) {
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
    public Optional<Reply> findReplyTo(PostId mention) {
        var options = new GetPostsOptions()
                .sinceId(mention.value())
                .maxResults(MOST_POSTS)
                .postFields(FIELDS);
        String account = x.account().id();
        Schemas.GetUsersPostsResponse response =
                x.request(client -> client.users().getPosts(account, options));
        List<Schemas.Post> posts = response.getData() == null ? List.of() : response.getData();
        recordCost(Category.X_OWN_POSTS, prices.ownRead().multiply(BigDecimal.valueOf(posts.size())));
        return posts.stream()
                .filter(post -> XPosts.isReplyTo(post, mention.value()))
                .findFirst()
                .map(post -> new Reply(new PostId(post.getId()), Instant.parse(post.getCreatedAt())));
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

    private void recordCost(Category category, BigDecimal usd) {
        if (usd.signum() > 0) {
            expenses.record(new Expense(category, usd, clock.instant()));
        }
    }
}
