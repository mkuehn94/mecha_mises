package zone.ancap.mechamises.application.inference.service;

import java.math.BigDecimal;

/** The model service broke off before the answer was finished. Trying again may help, and what was sent is paid for. */
public class IncompleteAnswerException extends ModelUnavailableException {

    private final BigDecimal costInUsd;

    public IncompleteAnswerException(String message, BigDecimal costInUsd) {
        super(message);
        this.costInUsd = costInUsd;
    }

    public BigDecimal costInUsd() {
        return costInUsd;
    }
}
