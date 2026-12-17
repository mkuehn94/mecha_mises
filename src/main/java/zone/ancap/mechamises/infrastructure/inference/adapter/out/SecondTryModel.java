package zone.ancap.mechamises.infrastructure.inference.adapter.out;

import zone.ancap.mechamises.application.inference.port.out.LanguageModel;
import zone.ancap.mechamises.application.inference.service.IncompleteAnswerException;
import zone.ancap.mechamises.domain.inference.Completion;
import zone.ancap.mechamises.domain.inference.ModelRequest;

/** Asks once more, right away, when an answer broke off. Any other problem is left to the caller, who waits first. */
public class SecondTryModel implements LanguageModel {

    private final LanguageModel model;

    public SecondTryModel(LanguageModel model) {
        this.model = model;
    }

    @Override
    public Completion complete(ModelRequest request) {
        try {
            return model.complete(request);
        } catch (IncompleteAnswerException e) {
            if (request.purpose() == zone.ancap.mechamises.domain.inference.Purpose.REVIEW) throw e;
            return model.complete(request);
        }
    }
}
