package zone.ancap.mechamises.infrastructure.inference.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import zone.ancap.mechamises.application.audit.port.out.Expenses;
import zone.ancap.mechamises.application.inference.service.IncompleteAnswerException;
import zone.ancap.mechamises.domain.audit.Category;
import zone.ancap.mechamises.domain.audit.Expense;
import zone.ancap.mechamises.domain.audit.Provider;
import zone.ancap.mechamises.domain.inference.Completion;
import zone.ancap.mechamises.domain.inference.ModelRequest;
import zone.ancap.mechamises.domain.inference.Purpose;

class CostRecordingModelTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");

    private final List<Expense> recorded = new ArrayList<>();

    @ParameterizedTest
    @CsvSource({"CLASSIFICATION, CLASSIFICATION", "SEARCH_TERMS, SEARCH_TERMS", "REPLY, REPLY"})
    void recordsTheCostUnderTheJobThatCausedIt(Purpose purpose, Category category) {
        Completion answer = ask(purpose, "0.002");

        assertThat(answer.text()).isEqualTo("Yes.");
        assertThat(recorded).containsExactly(new Expense(category, new BigDecimal("0.002"), NOW));
    }

    @Test
    void recordsTheCostOfAnAnswerThatBrokeOff() {
        var model = new CostRecordingModel(
                request -> {
                    throw new IncompleteAnswerException("broken off", new BigDecimal("0.001"));
                },
                new RecordedExpenses(),
                Clock.fixed(NOW, ZoneOffset.UTC));
        var request = new ModelRequest(Purpose.REPLY, "some-model", "Do it.", "input", 100);

        assertThatThrownBy(() -> model.complete(request)).isInstanceOf(IncompleteAnswerException.class);
        assertThat(recorded).containsExactly(new Expense(Category.REPLY, new BigDecimal("0.001"), NOW));
    }

    private Completion ask(Purpose purpose, String cost) {
        var model = new CostRecordingModel(
                request -> new Completion("Yes.", 10, 2, new BigDecimal(cost)),
                new RecordedExpenses(),
                Clock.fixed(NOW, ZoneOffset.UTC));
        return model.complete(new ModelRequest(purpose, "some-model", "Do it.", "input", 100));
    }

    private class RecordedExpenses implements Expenses {

        @Override
        public void record(Expense expense) {
            recorded.add(expense);
        }

        @Override
        public Map<Category, BigDecimal> spentByCategorySince(Instant start) {
            throw new UnsupportedOperationException();
        }

        @Override
        public BigDecimal spentSince(Instant start, Provider provider) {
            throw new UnsupportedOperationException();
        }
    }
}
