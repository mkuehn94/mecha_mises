package zone.ancap.mechamises.application.admin.port.in;

import java.util.List;
import java.util.Map;
import zone.ancap.mechamises.domain.admin.AlertRules;

public interface Alerts {
    record Settings(long revision, String chat, boolean configured, AlertRules rules) {}

    record Incident(long id, String code, String detail, long opened, Long acknowledged, Long closed, Long delivered) {}

    Settings current();

    void change(long revision, String chat, String token, AlertRules rules, String actor);

    List<Incident> active();

    List<Incident> history();

    void acknowledge(long id);

    void reconcile(Map<String, String> observed);

    void delivered(long id);

    java.util.Set<String> outages();
}
