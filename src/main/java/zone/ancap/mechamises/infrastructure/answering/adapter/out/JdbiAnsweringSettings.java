package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import org.jdbi.v3.core.Handle;
import org.jdbi.v3.core.Jdbi;
import zone.ancap.mechamises.application.answering.service.AnsweringSetting;
import zone.ancap.mechamises.application.answering.service.AnsweringSettings;
import zone.ancap.mechamises.domain.answering.Operator;

/** Keeps every change an operator makes. The newest one counts; without any, the value from the configuration does. */
public class JdbiAnsweringSettings implements AnsweringSettings.Provider {

    /** Who changed a setting, and when. */
    public record Change(int value, Operator by, Instant at) {}

    private final Map<AnsweringSetting, Integer> defaults;
    private final Jdbi jdbi;
    private final Clock clock;

    public JdbiAnsweringSettings(Map<AnsweringSetting, Integer> defaults, Jdbi jdbi, Clock clock) {
        this.defaults = Map.copyOf(defaults);
        this.jdbi = jdbi;
        this.clock = clock;
    }

    @Override
    public AnsweringSettings current() {
        return AnsweringSettings.from(values());
    }

    public Map<AnsweringSetting, Integer> values() {
        return jdbi.withHandle(this::values);
    }

    public Optional<Change> lastChange(AnsweringSetting setting) {
        return jdbi.withHandle(handle -> lastChange(handle, setting));
    }

    /** Stores the values that differ from the current ones, all together or none. */
    public void change(Map<AnsweringSetting, Integer> newValues, Operator operator) {
        jdbi.useTransaction(handle -> {
            Map<AnsweringSetting, Integer> oldValues = values(handle);
            newValues.forEach((setting, value) -> {
                if (!value.equals(oldValues.get(setting))) {
                    insert(handle, setting, value, operator);
                }
            });
        });
    }

    private Map<AnsweringSetting, Integer> values(Handle handle) {
        var values = new EnumMap<AnsweringSetting, Integer>(defaults);
        values.replaceAll((setting, value) ->
                lastChange(handle, setting).map(Change::value).orElse(value));
        return values;
    }

    private static Optional<Change> lastChange(Handle handle, AnsweringSetting setting) {
        return handle.createQuery("SELECT * FROM answering_setting_change WHERE name = :name ORDER BY id DESC LIMIT 1")
                .bind("name", setting.name())
                .map((row, context) -> new Change(
                        row.getInt("value"),
                        new Operator(row.getString("changed_by")),
                        Instant.ofEpochMilli(row.getLong("changed_at"))))
                .findOne();
    }

    private void insert(Handle handle, AnsweringSetting setting, int value, Operator operator) {
        handle.createUpdate("""
                        INSERT INTO answering_setting_change (name, value, changed_by, changed_at)
                        VALUES (:name, :value, :by, :at)
                        """)
                .bind("name", setting.name())
                .bind("value", value)
                .bind("by", operator.name())
                .bind("at", clock.millis())
                .execute();
    }
}
