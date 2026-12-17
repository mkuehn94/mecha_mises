package zone.ancap.mechamises.architecture.fixture.sharedmodel.shipping.domain;

import zone.ancap.mechamises.architecture.fixture.sharedmodel.ordering.domain.Order;

/** The mistake: one context's domain built on another context's domain. */
public record Shipment(Order order) {}
