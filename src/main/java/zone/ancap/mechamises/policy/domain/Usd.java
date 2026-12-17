package zone.ancap.mechamises.policy.domain;

import java.math.BigDecimal;

/** An amount of money in US dollars, the currency in which X and the inference provider charge. */
public record Usd(BigDecimal amount) {

    public Usd {
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("An amount of money cannot be negative: " + amount);
        }
        amount = amount.stripTrailingZeros();
    }

    public static Usd of(String amount) {
        return new Usd(new BigDecimal(amount));
    }

    public boolean isAtLeast(Usd other) {
        return amount.compareTo(other.amount) >= 0;
    }
}
