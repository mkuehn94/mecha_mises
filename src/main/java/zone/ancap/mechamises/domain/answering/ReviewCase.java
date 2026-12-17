package zone.ancap.mechamises.domain.answering;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

public record ReviewCase(
        String account,
        String mention,
        String question,
        String parent,
        IgnoreReason reason,
        String detail,
        Instant createdAt,
        Instant flaggedAt,
        int revision,
        Owner owner,
        String text) {
    public enum Owner {
        HUMAN,
        MODEL,
        DRAFT,
        DENIED
    }

    public enum Action {
        TAKE,
        DENY,
        DRAFT,
        MODEL
    }

    public record Command(String account, String mention, int revision, Action action, String text) {}

    public record Policy(
            String account,
            IgnoreReason reason,
            int version,
            boolean useModel,
            boolean allowPublish,
            BigDecimal dailyLimit,
            String prompt,
            Instant changedAt) {
        public Policy {
            if (reason != IgnoreReason.NO_ACCEPTABLE_REPLY && reason != IgnoreReason.NO_SOURCE_FOUND)
                throw new IllegalArgumentException("Invalid case reason");
            if (prompt == null || prompt.isBlank() || prompt.length() > 10000)
                throw new IllegalArgumentException("Invalid review prompt");
            if (dailyLimit == null || dailyLimit.signum() < 0)
                throw new IllegalArgumentException("Invalid review budget");
            if (allowPublish && !useModel) throw new IllegalArgumentException("Automatic review required");
        }
    }

    public record Evaluation(
            String model, String reply, String explanation, BigDecimal cost, List<Source> sources, boolean resolved) {
        public Evaluation {
            sources = List.copyOf(sources);
        }

        public boolean supported() {
            return resolved && !sources.isEmpty() && !reply.isBlank() && !explanation.isBlank();
        }
    }

    public record Event(
            int revision,
            Owner owner,
            String text,
            String model,
            String evidence,
            String explanation,
            BigDecimal cost,
            String actor,
            Instant at) {}

    public boolean fresh(RunPolicy mode, Instant now) {
        return mode.account().equals(account)
                && createdAt.plus(Duration.ofHours(mode.maxAgeHours())).isAfter(now);
    }

    public boolean eligible(Policy policy, RunPolicy mode, Instant now) {
        return revision == 0
                && policy.useModel()
                && flaggedAt.isAfter(policy.changedAt())
                && mode.automatic()
                && !mode.stopped()
                && fresh(mode, now);
    }
}
