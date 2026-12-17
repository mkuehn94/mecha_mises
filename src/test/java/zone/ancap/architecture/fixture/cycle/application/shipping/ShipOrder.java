package zone.ancap.architecture.fixture.cycle.application.shipping;

import zone.ancap.architecture.fixture.cycle.application.ordering.PlaceOrder;

public class ShipOrder {

    public PlaceOrder thenReorder() {
        return new PlaceOrder();
    }
}
