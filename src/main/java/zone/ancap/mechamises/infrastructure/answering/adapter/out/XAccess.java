package zone.ancap.mechamises.infrastructure.answering.adapter.out;

import com.x.xdk.XApiException;
import com.x.xdk.XClient;
import java.net.URI;
import java.util.function.Function;
import zone.ancap.mechamises.application.answering.service.ServiceUnavailableException;
import zone.ancap.mechamises.application.xaccount.port.out.Connections;
import zone.ancap.mechamises.application.xaccount.service.CurrentAccess;
import zone.ancap.mechamises.application.xaccount.service.NotConnectedException;
import zone.ancap.mechamises.application.xaccount.service.XRefusedException;
import zone.ancap.mechamises.application.xaccount.service.XUnavailableException;
import zone.ancap.mechamises.domain.xaccount.XAccount;

/** Makes requests to X in the name of the connected account. */
public class XAccess {

    private final URI apiUrl;
    private final Connections connections;
    private final CurrentAccess access;

    public XAccess(URI apiUrl, Connections connections, CurrentAccess access) {
        this.apiUrl = apiUrl;
        this.connections = connections;
        this.access = access;
    }

    boolean isConnected() {
        return connections.account().isPresent();
    }

    XAccount account() {
        return connections.account().orElseThrow(NotConnectedException::new);
    }

    /**
     * Makes one request.
     *
     * @throws ServiceUnavailableException if it fails, whatever the reason; its cause tells more
     */
    <T> T request(Function<XClient, T> request) {
        try (XClient client = XClient.builder()
                .baseUrl(apiUrl.toString())
                .accessToken(access.token())
                // When and whether to try again is decided by the callers.
                .retry(false)
                .build()) {
            return request.apply(client);
        } catch (XApiException | XRefusedException | XUnavailableException | NotConnectedException e) {
            throw new ServiceUnavailableException("X", e);
        }
    }
}
