package zone.ancap.mechamises.architecture.fixture.cycle.ordering.application;

import zone.ancap.mechamises.architecture.fixture.cycle.shipping.application.ShipOrder;

/** The mistake: ordering needs shipping while shipping needs ordering. */
public class PlaceOrder {

    public ShipOrder thenShip() {
        return new ShipOrder();
    }
}
