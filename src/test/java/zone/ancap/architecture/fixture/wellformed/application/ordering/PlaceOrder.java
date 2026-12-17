package zone.ancap.architecture.fixture.wellformed.application.ordering;

import java.time.Instant;
import zone.ancap.architecture.fixture.wellformed.domain.ordering.Order;

public class PlaceOrder {

    public Order place(String id) {
        return new Order(id, Instant.now());
    }
}
