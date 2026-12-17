package zone.ancap.mechamises.application.admin.port.in;

import java.util.List;
import java.util.Map;

public interface Statistics {
    record Range(long from, long until, long width) {}

    record Chart(String unit, Map<String, List<Double>> values) {}

    Map<String, Chart> charts(Range range);
}
