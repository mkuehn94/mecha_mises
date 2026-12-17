package zone.ancap.mechamises.application.policy.port.in;

import zone.ancap.mechamises.domain.policy.SpendingPlan;

public interface Spending {
    SpendingPlan current();

    void update(SpendingPlan next, String actor);
}
