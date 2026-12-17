package zone.ancap.architecture.fixture.cycle.application.ordering;

import zone.ancap.architecture.fixture.cycle.application.shipping.ShipOrder;

/** The mistake: ordering needs shipping while shipping needs ordering. */
public class PlaceOrder {

    public ShipOrder thenShip() {
        return new ShipOrder();
    }
}
