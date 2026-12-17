package zone.ancap.mechamises.architecture.fixture.wellformed.ordering.application;

import java.time.Instant;
import zone.ancap.mechamises.architecture.fixture.wellformed.ordering.domain.Order;

public class PlaceOrder {

    public Order place(String id) {
        return new Order(id, Instant.now());
    }
}
