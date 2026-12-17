package zone.ancap.mechamises.application.audit.port.out;

import java.util.function.Supplier;

public interface ModelBudget {
    <T> T reserveModel(Supplier<T> request);
}
