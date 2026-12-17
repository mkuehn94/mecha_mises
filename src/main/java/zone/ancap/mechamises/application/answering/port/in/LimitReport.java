package zone.ancap.mechamises.application.answering.port.in;

import java.util.List;

/** Port: shows the operator how close the bot is to its limits. Limits for single authors are left out. */
public interface LimitReport {

    List<Gauge> gauges();
}
