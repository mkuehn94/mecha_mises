package zone.ancap.mechamises.infrastructure.inference.adapter.out;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.TreeSet;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import zone.ancap.mechamises.application.inference.port.out.ModelCatalog;
import zone.ancap.mechamises.application.inference.service.ModelUnavailableException;
import zone.ancap.mechamises.infrastructure.inference.config.InferenceProperties;

public final class OpenAiModelCatalog implements ModelCatalog {
    private final InferenceProperties properties;
    private final JsonMapper json = new JsonMapper();

    public OpenAiModelCatalog(InferenceProperties properties) {
        this.properties = properties;
    }

    @Override
    public List<String> fetch() {
        if (properties.apiKey().isBlank()) throw new ModelUnavailableException("No inference key configured");
        URI endpoint = URI.create(properties.baseUrl().toString().replaceFirst("/$", "") + "/models");
        var request = HttpRequest.newBuilder(endpoint)
                .timeout(properties.timeout())
                .header("Authorization", "Bearer " + properties.apiKey())
                .header("Accept", "application/json")
                .GET()
                .build();
        try (var client =
                HttpClient.newBuilder().connectTimeout(properties.timeout()).build()) {
            var response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200)
                throw new ModelUnavailableException("Catalog HTTP " + response.statusCode());
            return ids(response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ModelUnavailableException("Interrupted model list request", e);
        } catch (IOException | JacksonException e) {
            throw new ModelUnavailableException("Cannot read model catalog", e);
        }
    }

    private List<String> ids(String body) {
        var data = json.readTree(body).path("data");
        if (!data.isArray()) throw new ModelUnavailableException("Missing model catalog");
        var ids = new TreeSet<String>();
        for (var item : data) {
            var id = item.path("id");
            if (!id.isString() || id.asString().isBlank()) throw new ModelUnavailableException("Invalid model ID");
            ids.add(id.asString());
        }
        return List.copyOf(ids);
    }
}
