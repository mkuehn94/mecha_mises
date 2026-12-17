package zone.ancap.mechamises.architecture.fixture.wellformed.ordering.adapter;

import zone.ancap.mechamises.architecture.fixture.wellformed.ordering.application.PlaceOrder;
import zone.ancap.mechamises.architecture.fixture.wellformed.ordering.domain.Order;

public class OrderEndpoint {

    private final PlaceOrder placeOrder = new PlaceOrder();

    public Order post(String id) {
        return placeOrder.place(id);
    }
}
