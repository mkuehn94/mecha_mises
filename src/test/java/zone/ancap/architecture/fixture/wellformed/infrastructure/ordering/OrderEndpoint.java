package zone.ancap.architecture.fixture.wellformed.infrastructure.ordering;

import zone.ancap.architecture.fixture.wellformed.application.ordering.PlaceOrder;
import zone.ancap.architecture.fixture.wellformed.domain.ordering.Order;

public class OrderEndpoint {

    private final PlaceOrder placeOrder = new PlaceOrder();

    public Order post(String id) {
        return placeOrder.place(id);
    }
}
