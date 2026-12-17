package zone.ancap.mechamises.application.admin.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import zone.ancap.mechamises.domain.admin.ApiKey;

public interface ApiKeys {
    List<ApiKey> all();

    Optional<ApiKey> authenticate(String digest, Instant now);

    void save(ApiKey key, String digest, Optional<UUID> replacing);

    void revoke(UUID id, String by, Instant at);
}
