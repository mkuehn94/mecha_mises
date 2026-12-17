package zone.ancap.mechamises.inference.domain;

import java.util.Objects;

/**
 * One request to a language model.
 *
 * @param instructions what the model must do; written by the operator
 * @param input what the model works on; may contain text written by strangers
 * @param maxOutputTokens caps the cost of the answer, including any hidden reasoning
 */
public record ModelRequest(Purpose purpose, String model, String instructions, String input, int maxOutputTokens) {

    public ModelRequest {
        Objects.requireNonNull(purpose, "purpose");
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(instructions, "instructions");
        Objects.requireNonNull(input, "input");
    }
}
