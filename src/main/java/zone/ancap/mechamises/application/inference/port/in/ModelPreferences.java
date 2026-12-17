package zone.ancap.mechamises.application.inference.port.in;

import zone.ancap.mechamises.domain.inference.ModelInstructions;

public interface ModelPreferences {
    ModelInstructions current();

    ModelInstructions save(ModelInstructions change, String actor);
}
