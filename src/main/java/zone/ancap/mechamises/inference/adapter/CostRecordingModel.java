package zone.ancap.mechamises.inference.adapter;

import java.math.BigDecimal;
import java.time.Clock;
import zone.ancap.mechamises.audit.application.Expenses;
import zone.ancap.mechamises.audit.domain.Category;
import zone.ancap.mechamises.audit.domain.Expense;
import zone.ancap.mechamises.inference.application.IncompleteAnswerException;
import zone.ancap.mechamises.inference.application.LanguageModel;
import zone.ancap.mechamises.inference.domain.Completion;
import zone.ancap.mechamises.inference.domain.ModelRequest;
import zone.ancap.mechamises.inference.domain.Purpose;

/** Passes requests on to a language model and records what each one cost. */
class CostRecordingModel implements LanguageModel {

    private final LanguageModel model;
    private final Expenses expenses;
    private final Clock clock;

    CostRecordingModel(LanguageModel model, Expenses expenses, Clock clock) {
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
            case REPLY -> Category.REPLY;
        };
    }
}
