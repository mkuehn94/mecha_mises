package zone.ancap.mechamises.answering.adapter;

import com.x.xdk.XApiException;
import com.x.xdk.XClient;
import java.net.URI;
import java.util.function.Function;
import zone.ancap.mechamises.answering.application.ServiceUnavailableException;
import zone.ancap.mechamises.xaccount.application.Connections;
import zone.ancap.mechamises.xaccount.application.CurrentAccess;
import zone.ancap.mechamises.xaccount.application.NotConnectedException;
import zone.ancap.mechamises.xaccount.application.XRefusedException;
import zone.ancap.mechamises.xaccount.application.XUnavailableException;
import zone.ancap.mechamises.xaccount.domain.XAccount;

/** Makes requests to X in the name of the connected account. */
class XAccess {

    private final URI apiUrl;
    private final Connections connections;
    private final CurrentAccess access;

    XAccess(URI apiUrl, Connections connections, CurrentAccess access) {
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
