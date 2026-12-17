package zone.ancap.mechamises.application.answering.port.out;

import java.util.function.Supplier;

public interface ProcessingSteps {
    <T> T run(String name, Supplier<T> action);

    ProcessingSteps SILENT = new ProcessingSteps() {
        public <T> T run(String name, Supplier<T> action) {
            return action.get();
        }
    };
}
