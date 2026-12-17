package zone.ancap.architecture.fixture.sharedmodel.domain.shipping;

import zone.ancap.architecture.fixture.sharedmodel.domain.ordering.Order;

/** The mistake: one context's domain built on another context's domain. */
public record Shipment(Order order) {}
