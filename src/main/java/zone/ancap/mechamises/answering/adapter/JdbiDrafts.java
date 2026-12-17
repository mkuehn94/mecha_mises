package zone.ancap.mechamises.answering.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.jdbi.v3.core.Jdbi;
import org.jdbi.v3.core.statement.Update;
import zone.ancap.mechamises.answering.application.Drafts;
import zone.ancap.mechamises.answering.domain.Draft;
import zone.ancap.mechamises.answering.domain.Draft.Status;
import zone.ancap.mechamises.answering.domain.DraftId;
import zone.ancap.mechamises.answering.domain.Operator;
import zone.ancap.mechamises.answering.domain.PostId;
import zone.ancap.mechamises.answering.domain.Reply;
import zone.ancap.mechamises.answering.domain.ReplyText;
import zone.ancap.mechamises.answering.domain.Review;

/** Stores drafts in the database, one row each. Columns that do not apply to a draft's status are empty. */
public class JdbiDrafts implements Drafts {

    private static final String SAVE = """
            INSERT INTO draft
                (id, mention_id, text, written_at, status, reviewed_by, reviewed_at, expired_at, reply_id, posted_at)
            VALUES
                (:id, :mention, :text, :writtenAt, :status, :reviewedBy, :reviewedAt, :expiredAt, :replyId, :postedAt)
            ON CONFLICT (id) DO UPDATE SET
                status = excluded.status,
                reviewed_by = excluded.reviewed_by,
                reviewed_at = excluded.reviewed_at,
                expired_at = excluded.expired_at,
                reply_id = excluded.reply_id,
                posted_at = excluded.posted_at
            """;

    private final Jdbi jdbi;

    public JdbiDrafts(Jdbi jdbi) {
        this.jdbi = jdbi;
    }

    @Override
    public void save(Draft draft) {
        jdbi.useHandle(handle -> {
            Update update = handle.createUpdate(SAVE)
                    .bind("id", draft.id().value().toString())
                    .bind("mention", draft.mention().value())
                    .bind("text", draft.text().value())
                    .bind("writtenAt", draft.writtenAt().toEpochMilli())
                    .bind("status", draft.status().name());
            bindReview(update, reviewOf(draft.status()));
            bindExpiry(update, draft.status());
            bindReply(update, draft.status());
            update.execute();
        });
    }

    @Override
    public Optional<Draft> find(DraftId id) {
        return jdbi.withHandle(handle -> handle.createQuery("SELECT * FROM draft WHERE id = :id")
                .bind("id", id.value().toString())
                .map((row, context) -> toDraft(row))
                .findOne());
    }

    @Override
    public boolean existsFor(PostId mention) {
        return jdbi.withHandle(
                handle -> handle.createQuery("SELECT EXISTS (SELECT 1 FROM draft WHERE mention_id = :mention)")
                        .bind("mention", mention.value())
                        .mapTo(Boolean.class)
                        .one());
    }

    private static Optional<Review> reviewOf(Status status) {
        return switch (status) {
            case Status.Approved(Review approval) -> Optional.of(approval);
            case Status.Posted(Review approval, Reply _) -> Optional.of(approval);
            case Status.Denied(Review denial) -> Optional.of(denial);
            case Status.Pending(), Status.Expired(Instant _) -> Optional.empty();
        };
    }

    private static void bindReview(Update update, Optional<Review> review) {
        update.bind("reviewedBy", review.map(r -> r.by().name()).orElse(null));
        update.bind("reviewedAt", review.map(r -> r.at().toEpochMilli()).orElse(null));
    }

    private static void bindExpiry(Update update, Status status) {
        update.bind("expiredAt", status instanceof Status.Expired(Instant at) ? (Long) at.toEpochMilli() : null);
    }

    private static void bindReply(Update update, Status status) {
        Reply reply = status instanceof Status.Posted posted ? posted.reply() : null;
        update.bind("replyId", reply == null ? null : reply.id().value());
        update.bind("postedAt", reply == null ? null : (Long) reply.postedAt().toEpochMilli());
    }

    private static Draft toDraft(ResultSet row) throws SQLException {
        return new Draft(
                new DraftId(UUID.fromString(row.getString("id"))),
                new PostId(row.getString("mention_id")),
                new ReplyText(row.getString("text")),
                instant(row, "written_at"),
                toStatus(row));
    }

    private static Status toStatus(ResultSet row) throws SQLException {
        String status = row.getString("status");
        return switch (status) {
            case "pending" -> new Status.Pending();
            case "approved" -> new Status.Approved(toReview(row));
            case "denied" -> new Status.Denied(toReview(row));
            case "expired" -> new Status.Expired(instant(row, "expired_at"));
            case "posted" -> new Status.Posted(toReview(row), toReply(row));
            default -> throw new IllegalStateException("Unknown draft status in the database: " + status);
        };
    }

    private static Review toReview(ResultSet row) throws SQLException {
        return new Review(new Operator(row.getString("reviewed_by")), instant(row, "reviewed_at"));
    }

    private static Reply toReply(ResultSet row) throws SQLException {
        return new Reply(new PostId(row.getString("reply_id")), instant(row, "posted_at"));
    }

    private static Instant instant(ResultSet row, String column) throws SQLException {
        return Instant.ofEpochMilli(row.getLong(column));
    }
}
