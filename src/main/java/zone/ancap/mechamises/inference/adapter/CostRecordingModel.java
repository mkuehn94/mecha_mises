package zone.ancap.mechamises.inference.adapter;

import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zone.ancap.mechamises.audit.application.Expenses;
import zone.ancap.mechamises.audit.domain.Category;
import zone.ancap.mechamises.audit.domain.Expense;
import zone.ancap.mechamises.inference.application.LanguageModel;
import zone.ancap.mechamises.inference.domain.Completion;
import zone.ancap.mechamises.inference.domain.ModelRequest;
import zone.ancap.mechamises.inference.domain.Purpose;

/** Passes requests on to a language model and records what each one cost. */
class CostRecordingModel implements LanguageModel {

    private static final Logger log = LoggerFactory.getLogger(CostRecordingModel.class);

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
        Completion completion = model.complete(request);
        if (completion.costInUsd().signum() == 0) {
            log.warn("{} did not report a cost, so the model budget cannot count this call", request.model());
        }
        expenses.record(new Expense(categoryOf(request.purpose()), completion.costInUsd(), clock.instant()));
        return completion;
    }

    private static Category categoryOf(Purpose purpose) {
        return switch (purpose) {
            case CLASSIFICATION -> Category.CLASSIFICATION;
            case SEARCH_TERMS -> Category.SEARCH_TERMS;
            case REPLY -> Category.REPLY;
        };
    }
}
