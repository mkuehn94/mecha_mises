package zone.ancap.mechamises.infrastructure.xaccount.adapter.in;

import java.net.URI;
import java.security.Principal;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import zone.ancap.mechamises.application.xaccount.port.out.Connections;
import zone.ancap.mechamises.application.xaccount.service.ConnectAccount;
import zone.ancap.mechamises.domain.xaccount.SignInAttempt;
import zone.ancap.mechamises.domain.xaccount.XAccount;
import zone.ancap.mechamises.infrastructure.xaccount.config.XProperties;

@RestController
@RequestMapping("/api/v1/x")
class XAccountApi {
    record Status(boolean configured, XAccount account) {}

    record Authorization(URI url) {}

    record Callback(String state, String code) {}

    private record Pending(String operator, SignInAttempt attempt, Instant deadline) {}

    private final ConnectAccount connect;
    private final Connections connections;
    private final XProperties properties;
    private Pending pending;

    XAccountApi(ConnectAccount connect, Connections connections, XProperties properties) {
        this.connect = connect;
        this.connections = connections;
        this.properties = properties;
    }

    @GetMapping("/status")
    Status status() {
        return new Status(properties.isComplete(), connections.account().orElse(null));
    }

    @PostMapping("/connect")
    synchronized Authorization begin(Principal operator) {
        if (!properties.isComplete()) throw new ResponseStatusException(HttpStatus.CONFLICT);
        pending = new Pending(operator.getName(), connect.begin(), Instant.now().plusSeconds(600));
        return new Authorization(pending.attempt().url());
    }

    @PostMapping("/callback")
    synchronized XAccount complete(@RequestBody Callback request, Principal operator) {
        if (pending == null
                || !pending.operator().equals(operator.getName())
                || !Instant.now().isBefore(pending.deadline())
                || !pending.attempt().state().equals(request.state())
                || request.code() == null
                || request.code().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        var attempt = pending.attempt();
        pending = null;
        return connect.finish(attempt, request.code());
    }

    @PostMapping("/disconnect")
    synchronized Status disconnect() {
        pending = null;
        connections.disconnect();
        return status();
    }
}
