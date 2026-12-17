package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import zone.ancap.mechamises.application.admin.port.in.Statistics;
import zone.ancap.mechamises.application.admin.port.in.Statistics.*;

public record Dashboard(Range range, Map<String, Chart> charts) {
    public record Filter(Integer days, LocalDate start, LocalDate end) {
        Range interval(long now) {
            if (start == null && end == null) {
                int count = days == null ? 1 : days;
                if (!Set.of(1, 7, 30).contains(count)) throw invalid();
                return new Range(
                        now - Duration.ofDays(count).toMillis(),
                        now,
                        Duration.ofHours(count == 1 ? 1 : 24).toMillis());
            }
            return customPeriod(now);
        }

        private Range customPeriod(long now) {
            if (start == null || end == null || start.isAfter(end) || start.getYear() < 1970 || end.getYear() > 9999)
                throw invalid();
            long from = start.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli();
            long until = Math.min(
                    now,
                    end.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli());
            if (until <= from || until - from > Duration.ofDays(90).toMillis()) throw invalid();
            return new Range(
                    from, until, Duration.ofHours(start.equals(end) ? 1 : 24).toMillis());
        }

        private static ResponseStatusException invalid() {
            return new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }

    static Dashboard load(Statistics statistics, Filter filter, long now) {
        Range range = filter.interval(now);
        return new Dashboard(range, statistics.charts(range));
    }

    public double scale(String id) {
        return charts.get(id).values().values().stream()
                .flatMap(List::stream)
                .filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue)
                .filter(value -> value > 0)
                .max()
                .orElse(1);
    }
}
