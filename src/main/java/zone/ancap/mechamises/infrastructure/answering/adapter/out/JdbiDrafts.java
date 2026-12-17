package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jdbi.v3.core.Handle;
import org.jdbi.v3.core.Jdbi;
import org.jdbi.v3.core.statement.Update;
import zone.ancap.mechamises.application.answering.port.out.Drafts;
import zone.ancap.mechamises.domain.answering.Draft;
import zone.ancap.mechamises.domain.answering.Draft.Status;
import zone.ancap.mechamises.domain.answering.DraftId;
import zone.ancap.mechamises.domain.answering.Operator;
import zone.ancap.mechamises.domain.answering.PostId;
import zone.ancap.mechamises.domain.answering.Reply;
import zone.ancap.mechamises.domain.answering.ReplyText;
import zone.ancap.mechamises.domain.answering.Review;
import zone.ancap.mechamises.domain.answering.Source;

/** Stores drafts in the database, one row each. Columns that do not apply to a draft's status are empty. */
public class JdbiDrafts implements Drafts {

    private static final String SAVE = """
            INSERT INTO draft
                (x_account_id, id, mention_id, version, text, written_at, status, reviewed_by, reviewed_at, expired_at, reply_id, posted_at)
            VALUES
                ((SELECT account_id FROM current_bot), :id, :mention, :version, :text, :writtenAt, :status, :reviewedBy, :reviewedAt, :expiredAt, :replyId, :postedAt)
            ON CONFLICT (id) DO UPDATE SET
                version = excluded.version, text = excluded.text,
                status = excluded.status,
                reviewed_by = excluded.reviewed_by,
                reviewed_at = excluded.reviewed_at,
                expired_at = excluded.expired_at,
                reply_id = excluded.reply_id,
                posted_at = excluded.posted_at
                WHERE draft.x_account_id = excluded.x_account_id AND (
                    (draft.version = excluded.version AND draft.text = excluded.text)
                    OR (draft.status = 'pending' AND excluded.status = 'pending' AND draft.version + 1 = excluded.version))
            """;

    private final Jdbi jdbi;

    public JdbiDrafts(Jdbi jdbi) {
        this.jdbi = jdbi;
    }

    @Override
    public void save(Draft draft) {
        jdbi.useTransaction(handle -> {
            Update update = handle.createUpdate(SAVE)
                    .bind("id", draft.id().value().toString())
                    .bind("mention", draft.mention().value())
                    .bind("version", draft.version())
                    .bind("text", draft.text().value())
                    .bind("writtenAt", draft.writtenAt().toEpochMilli())
                    .bind("status", draft.status().name());
            bindReview(update, reviewOf(draft.status()));
            bindExpiry(update, draft.status());
            bindReply(update, draft.status());
            if (update.execute() != 1) {
                throw new IllegalStateException("Draft belongs to another account");
            }
            saveSources(handle, draft);
            if (draft.version() > 0 && draft.status() instanceof Status.Pending) {
                saveRevision(handle, draft);
            }
        });
    }

    @Override
    public boolean claim(UUID requestId, Draft draft, Operator operator, boolean retry) {
        return jdbi.withHandle(h -> h.createUpdate("""
            INSERT INTO publication_request(request_id,draft_id,version,operator,retry)
            SELECT :requestId,id,version,:operator,:retry FROM active_draft
            WHERE id=:id AND version=:version AND status=:status
            ON CONFLICT(request_id) DO NOTHING
            """)
                        .bind("requestId", requestId.toString())
                        .bind("operator", operator.name())
                        .bind("retry", retry)
                        .bind("id", draft.id().value().toString())
                        .bind("version", draft.version())
                        .bind("status", draft.status().name())
                        .execute()
                == 1);
    }

    @Override
    public Optional<Draft> find(DraftId id) {
        return jdbi.withHandle(handle -> handle.createQuery("SELECT * FROM active_draft WHERE id = :id")
                .bind("id", id.value().toString())
                .map((row, context) -> toDraft(row, handle))
                .findOne());
    }

    @Override
    public List<Draft> open() {
        return jdbi.withHandle(handle -> handle.createQuery(
                        "SELECT * FROM active_draft WHERE status IN ('pending', 'approved') ORDER BY written_at")
                .map((row, context) -> toDraft(row, handle))
                .list());
    }

    @Override
    public List<Draft> finished(int most) {
        return jdbi.withHandle(handle -> handle.createQuery("""
                        SELECT * FROM active_draft WHERE status IN ('posted', 'denied', 'expired')
                        ORDER BY COALESCE(posted_at, expired_at, reviewed_at) DESC LIMIT :most
                        """)
                .bind("most", most)
                .map((row, context) -> toDraft(row, handle))
                .list());
    }

    @Override
    public boolean existsFor(PostId mention) {
        return jdbi.withHandle(
                handle -> handle.createQuery("SELECT EXISTS (SELECT 1 FROM active_draft WHERE mention_id = :mention)")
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

    /** A regenerated reply may cite a different number of passages. */
    private static void saveSources(Handle handle, Draft draft) {
        if (draft.version() > 0 && draft.status() instanceof Status.Pending) {
            handle.execute(
                    "DELETE FROM draft_source WHERE draft_id=?",
                    draft.id().value().toString());
        }
        for (int position = 0; position < draft.sources().size(); position++) {
            Source source = draft.sources().get(position);
            handle.createUpdate("""
                            INSERT INTO draft_source (draft_id, position, title, passage)
                            VALUES (:draft, :position, :title, :passage)
                            ON CONFLICT (draft_id, position) DO NOTHING
                            """)
                    .bind("draft", draft.id().value().toString())
                    .bind("position", position)
                    .bind("title", source.title())
                    .bind("passage", source.passage())
                    .execute();
        }
    }

    private static List<Source> sourcesOf(Handle handle, String draftId) {
        return handle.createQuery("SELECT title, passage FROM draft_source WHERE draft_id = :id ORDER BY position")
                .bind("id", draftId)
                .map((row, context) -> new Source(row.getString("title"), row.getString("passage")))
                .list();
    }

    private static void saveRevision(Handle handle, Draft draft) {
        Draft.Revision change = draft.revisions().getLast();
        handle.createUpdate("""
            INSERT INTO draft_revision(draft_id,version,previous_text,edited_by,edited_at)
            VALUES(:id,:version,:previous,:actor,:at)
            ON CONFLICT(draft_id,version) DO NOTHING
            """)
                .bind("id", draft.id().value().toString())
                .bind("version", draft.version())
                .bind("previous", change.previous().value())
                .bind("actor", change.editor().name())
                .bind("at", change.at().toEpochMilli())
                .execute();
    }

    private static List<Draft.Revision> revisions(Handle handle, ResultSet draft) throws SQLException {
        if (draft.getInt("version") == 0) return List.of();
        return handle.createQuery("SELECT * FROM draft_revision WHERE draft_id=:id ORDER BY version")
                .bind("id", draft.getString("id"))
                .map((row, context) -> new Draft.Revision(
                        new ReplyText(row.getString("previous_text")),
                        new Operator(row.getString("edited_by")),
                        instant(row, "edited_at")))
                .list();
    }

    private static Draft toDraft(ResultSet row, Handle handle) throws SQLException {
        return new Draft(
                new DraftId(UUID.fromString(row.getString("id"))),
                new PostId(row.getString("mention_id")),
                new ReplyText(row.getString("text")),
                sourcesOf(handle, row.getString("id")),
                instant(row, "written_at"),
                toStatus(row),
                revisions(handle, row));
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
