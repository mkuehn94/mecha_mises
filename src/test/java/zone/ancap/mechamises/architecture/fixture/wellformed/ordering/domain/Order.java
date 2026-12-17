package zone.ancap.mechamises.architecture.fixture.wellformed.ordering.domain;

import java.time.Instant;

public record Order(String id, Instant placedAt) {}
