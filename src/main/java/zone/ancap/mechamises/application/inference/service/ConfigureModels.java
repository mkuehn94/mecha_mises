package zone.ancap.mechamises.application.inference.service;

import java.time.Clock;
import java.time.Instant;
import java.util.ConcurrentModificationException;
import java.util.List;
import zone.ancap.mechamises.application.inference.port.in.ModelSelection;
import zone.ancap.mechamises.application.inference.port.out.ModelCatalog;
import zone.ancap.mechamises.application.inference.port.out.ModelHistory;
import zone.ancap.mechamises.application.inference.port.out.ModelHistory.Version;
import zone.ancap.mechamises.domain.inference.ModelAssignments;

public final class ConfigureModels implements ModelSelection {
    private final ModelCatalog catalog;
    private final ModelHistory history;
    private final Clock clock;
    private List<String> ids = List.of();
    private Instant fetchedAt;

    public ConfigureModels(ModelCatalog catalog, ModelHistory history, Clock clock) {
        this.catalog = catalog;
        this.history = history;
        this.clock = clock;
    }

    @Override
    public synchronized void forgetCatalog() {
        ids = List.of();
        fetchedAt = null;
    }

    @Override
    public synchronized Options refresh() {
        try {
            ids = List.copyOf(catalog.fetch());
            fetchedAt = clock.instant();
        } catch (ModelUnavailableException offline) {
            return new Options(current(), ids, fetchedAt, true);
        }
        return new Options(current(), ids, fetchedAt, false);
    }

    @Override
    public Version current() {
        return history.latest();
    }

    @Override
    public synchronized void assign(long version, ModelAssignments choices, String operator) {
        var previous = current();
        if (version != previous.version()) throw new ConcurrentModificationException();
        choices.validateChangesFrom(previous.models(), ids);
        history.save(version, choices, operator, clock.instant());
    }
}
