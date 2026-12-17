package zone.ancap.mechamises.application.answering.port.in;

import zone.ancap.mechamises.domain.answering.RunPolicy;

public interface Operations {
    RunPolicy current();

    void change(RunPolicy request, String actor);

    void stop(String actor);
}
