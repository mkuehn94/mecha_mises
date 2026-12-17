package zone.ancap.mechamises.application.admin.port.in;

import java.util.List;
import java.util.Optional;

public interface Activity {
    record Filter(String queue, String author, Long poll, Long from, Long until, Integer page) {}

    record Poll(
            long id,
            long started,
            Long finished,
            int pages,
            int fetched,
            int inserted,
            String error,
            java.math.BigDecimal usd) {}

    record Count(String queue, long total, long oldest) {}

    record Snapshot(List<Count> queues, List<Poll> polls) {}

    record Entry(
            String id,
            String author,
            String text,
            String queue,
            long received,
            Long poll,
            String step,
            int failures,
            String reason,
            String language) {}

    record Step(
            String name,
            long started,
            Long finished,
            String status,
            String detail,
            int attempt,
            String models,
            java.math.BigDecimal usd) {}

    Snapshot snapshot();

    List<Entry> entries(Filter filter, int size);

    Optional<Entry> mention(String id);

    List<Step> steps(String id);
}
