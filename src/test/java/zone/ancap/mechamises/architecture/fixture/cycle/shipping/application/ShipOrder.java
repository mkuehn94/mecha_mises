package zone.ancap.mechamises.architecture.fixture.cycle.shipping.application;

import zone.ancap.mechamises.architecture.fixture.cycle.ordering.application.PlaceOrder;

public class ShipOrder {

    public PlaceOrder thenReorder() {
        return new PlaceOrder();
    }
}
