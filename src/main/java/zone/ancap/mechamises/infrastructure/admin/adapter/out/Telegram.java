package zone.ancap.mechamises.infrastructure.admin.adapter.out;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import zone.ancap.mechamises.application.admin.port.out.AlertDelivery;

@Component
class Telegram implements AlertDelivery {
    private final JdbiAlerts alerts;
    private final ObjectMapper json;
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    Telegram(JdbiAlerts alerts, ObjectMapper json) {
        this.alerts = alerts;
        this.json = json;
    }

    @Override
    public boolean send(long settingsVersion, String text) {
        try (var client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build()) {
            var settings = alerts.current();
            if (settings.revision() != settingsVersion
                    || !settings.configured()
                    || settings.chat().isBlank()) return false;
            String secret = alerts.secret(settingsVersion);
            String body = "chat_id=" + settings.chat() + "&text=" + URLEncoder.encode(text, StandardCharsets.UTF_8);
            HttpRequest request = HttpRequest.newBuilder(
                            URI.create("https://api.telegram.org/bot" + secret + "/sendMessage"))
                    .timeout(TIMEOUT)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            return response.statusCode() == 200
                    && json.readTree(response.body()).path("ok").asBoolean();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        } catch (java.io.IOException | RuntimeException failure) {
            // Telegram request URLs contain the bot token. Do not log exceptions or request details.
            return false;
        }
    }
}
