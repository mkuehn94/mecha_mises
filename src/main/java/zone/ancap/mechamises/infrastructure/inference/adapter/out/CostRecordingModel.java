package zone.ancap.mechamises.infrastructure.inference.adapter.out;

import java.math.BigDecimal;
import java.time.Clock;
import zone.ancap.mechamises.application.audit.port.out.Expenses;
import zone.ancap.mechamises.application.inference.port.out.LanguageModel;
import zone.ancap.mechamises.application.inference.service.IncompleteAnswerException;
import zone.ancap.mechamises.domain.audit.Category;
import zone.ancap.mechamises.domain.audit.Expense;
import zone.ancap.mechamises.domain.inference.Completion;
import zone.ancap.mechamises.domain.inference.ModelRequest;
import zone.ancap.mechamises.domain.inference.Purpose;

/** Passes requests on to a language model and records what each one cost. */
public class CostRecordingModel implements LanguageModel {

    private final LanguageModel model;
    private final Expenses expenses;
    private final Clock clock;

    public CostRecordingModel(LanguageModel model, Expenses expenses, Clock clock) {
        this.model = model;
        this.expenses = expenses;
        this.clock = clock;
    }

    @Override
    public Completion complete(ModelRequest request) {
        try {
            Completion completion = model.complete(request);
            record(request, completion.costInUsd());
            return completion;
        } catch (IncompleteAnswerException e) {
            record(request, e.costInUsd());
            throw e;
        }
    }

    private void record(ModelRequest request, BigDecimal costInUsd) {
        expenses.record(new Expense(categoryOf(request.purpose()), costInUsd, clock.instant()));
    }

    private static Category categoryOf(Purpose purpose) {
        return switch (purpose) {
            case CLASSIFICATION -> Category.CLASSIFICATION;
            case SEARCH_TERMS -> Category.SEARCH_TERMS;
            case REPLY, REVIEW -> Category.REPLY;
        };
    }
}
