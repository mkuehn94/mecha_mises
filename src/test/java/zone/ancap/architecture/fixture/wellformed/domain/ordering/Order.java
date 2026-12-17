package zone.ancap.architecture.fixture.wellformed.domain.ordering;

import java.time.Instant;

public record Order(String id, Instant placedAt) {}
