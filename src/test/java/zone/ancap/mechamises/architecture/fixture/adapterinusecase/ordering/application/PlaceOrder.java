package zone.ancap.mechamises.architecture.fixture.adapterinusecase.ordering.application;

import zone.ancap.mechamises.architecture.fixture.adapterinusecase.ordering.adapter.OrderDatabase;

/** The mistake: a use case that calls an adapter directly instead of going through a port. */
public class PlaceOrder {

    private final OrderDatabase database = new OrderDatabase();

    public void place(String orderId) {
        database.save(orderId);
    }
}
