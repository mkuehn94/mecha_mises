package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import java.util.Objects;
import zone.ancap.mechamises.domain.inference.ModelAssignments;

/** Which model does which job, and the instructions it gets. */
public record ModelSettings(Job classification, Job searchTerms, Job reply) {

    public ModelSettings using(ModelAssignments ids) {
        return new ModelSettings(
                new Job(ids.classification(), classification.instructions()),
                new Job(ids.searchTerms(), searchTerms.instructions()),
                new Job(ids.reply(), reply.instructions()));
    }

    public record Job(String model, String instructions) {

        public Job {
            Objects.requireNonNull(model, "model");
            Objects.requireNonNull(instructions, "instructions");
        }
    }

    /** Provides the settings in force right now, because the operator can change them at any time. */
    public interface Provider {

        ModelSettings current();
    }
}
