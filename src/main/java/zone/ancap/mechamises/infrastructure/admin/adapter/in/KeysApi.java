package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import zone.ancap.mechamises.application.admin.service.ManageKeys;
import zone.ancap.mechamises.application.admin.service.ManageKeys.Actor;
import zone.ancap.mechamises.application.admin.service.ManageKeys.Issued;
import zone.ancap.mechamises.domain.admin.ApiKey;
import zone.ancap.mechamises.domain.admin.ApiKey.Permission;

@RestController
@RequestMapping("/api/v1/keys")
class KeysApi {
    private final ManageKeys keys;

    KeysApi(ManageKeys keys) {
        this.keys = keys;
    }

    record Request(String name, Set<Permission> permissions, Instant expiresAt) {}

    @GetMapping
    List<ApiKey> list() {
        return keys.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Issued create(Authentication auth, @RequestBody Request request) {
        if (request.expiresAt() == null) throw new IllegalArgumentException("Expiry required");
        var permissions = request.permissions() == null ? Set.of(Permission.READ) : request.permissions();
        return keys.create(actor(auth), request.name(), permissions, request.expiresAt());
    }

    @PostMapping("/{id}/rotate")
    Issued rotate(Authentication auth, @PathVariable UUID id) {
        return keys.rotate(actor(auth), id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revoke(Authentication auth, @PathVariable UUID id) {
        keys.revoke(actor(auth), id);
    }

    private static Actor actor(Authentication auth) {
        return Actor.key((ApiKey) auth.getDetails());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    void invalid() {}

    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    void missing() {}

    @ExceptionHandler(SecurityException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    void forbidden() {}
}
