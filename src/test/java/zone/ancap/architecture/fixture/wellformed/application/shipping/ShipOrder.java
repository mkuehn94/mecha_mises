package zone.ancap.architecture.fixture.wellformed.application.shipping;

import zone.ancap.architecture.fixture.wellformed.application.ordering.PlaceOrder;

/** Another context may use this one through its application layer. */
public class ShipOrder {

    private final PlaceOrder placeOrder = new PlaceOrder();

    public String ship(String id) {
        return placeOrder.place(id).id();
    }
}
