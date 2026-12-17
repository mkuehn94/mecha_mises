package zone.ancap.mechamises.architecture.fixture.wellformed.shipping.application;

import zone.ancap.mechamises.architecture.fixture.wellformed.ordering.application.PlaceOrder;

/** Another context may use this one through its application layer. */
public class ShipOrder {

    private final PlaceOrder placeOrder = new PlaceOrder();

    public String ship(String id) {
        return placeOrder.place(id).id();
    }
}
