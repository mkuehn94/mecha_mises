package zone.ancap.mechamises.inference.adapter;

import zone.ancap.mechamises.inference.application.IncompleteAnswerException;
import zone.ancap.mechamises.inference.application.LanguageModel;
import zone.ancap.mechamises.inference.domain.Completion;
import zone.ancap.mechamises.inference.domain.ModelRequest;

/** Asks once more, right away, when an answer broke off. Any other problem is left to the caller, who waits first. */
class SecondTryModel implements LanguageModel {

    private final LanguageModel model;

    SecondTryModel(LanguageModel model) {
        this.model = model;
    }

    @Override
    public Completion complete(ModelRequest request) {
        try {
            return model.complete(request);
        } catch (IncompleteAnswerException e) {
            return model.complete(request);
        }
    }
}
