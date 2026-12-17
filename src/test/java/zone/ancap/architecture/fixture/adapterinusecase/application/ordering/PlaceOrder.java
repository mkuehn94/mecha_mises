package zone.ancap.architecture.fixture.adapterinusecase.application.ordering;

import zone.ancap.architecture.fixture.adapterinusecase.infrastructure.ordering.OrderDatabase;

/** The mistake: a use case that calls an adapter directly instead of going through a port. */
public class PlaceOrder {

    private final OrderDatabase database = new OrderDatabase();

    public void place(String orderId) {
        database.save(orderId);
    }
}
