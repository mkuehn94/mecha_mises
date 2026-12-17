package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.jdbi.v3.core.Jdbi;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import zone.ancap.mechamises.application.admin.service.ManageKeys;
import zone.ancap.mechamises.application.inference.port.out.ModelCatalog;
import zone.ancap.mechamises.domain.admin.ApiKey.Permission;
import zone.ancap.mechamises.infrastructure.answering.adapter.out.ChatHistory;

@AutoConfigureMockMvc
@SpringBootTest(properties = "contract.test=true")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ApiContractTest {
    private static final String PREFIX = "/api/v1";

    record Route(String verb, String path) {}

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mvc;

    @Autowired
    FilterChainProxy security;

    @Autowired
    ManageKeys keys;

    @Autowired
    MockMvc client;

    @Autowired
    ChatHistory chats;

    @Autowired
    Jdbi db;

    @MockitoBean
    ModelCatalog offlineCatalog;

    private String chat;
    final Map<Route, HandlerMethod> actual = new LinkedHashMap<>();
    final Map<Route, JsonNode> documented = new LinkedHashMap<>();
    final Map<Permission, String> credentials = new EnumMap<>(Permission.class);

    private OpenApiSchema contract;
    private final JsonMapper json = new JsonMapper();

    @TestFactory
    List<DynamicTest> requestAndResponseContracts() {
        return actual.entrySet().stream()
                .map(entry -> DynamicTest.dynamicTest(
                        entry.getKey().toString(),
                        () -> contract.verify(entry.getValue(), documented.get(entry.getKey()))))
                .toList();
    }

    @TestFactory
    List<DynamicTest> actualGetResponses() {
        return documented.entrySet().stream()
                .filter(entry -> entry.getKey().verb.equals("GET"))
                .map(entry -> DynamicTest.dynamicTest(entry.getKey().path, () -> {
                    var route = entry.getKey();
                    var operation = entry.getValue();
                    String id = route.path.startsWith(PREFIX + "/chat/") ? chat : "9001";
                    String bearer = credentials.get(
                            Permission.valueOf(operation.path("x-permission").asString()));
                    var response = client.perform(get(route.path, id).header("Authorization", bearer))
                            .andExpect(status().isOk())
                            .andReturn()
                            .getResponse();
                    var schema = operation.at("/responses/200/content/application~1json/schema");
                    contract.validate(route.path, json.readTree(response.getContentAsByteArray()), schema);
                }))
                .toList();
    }

    @TestFactory
    List<DynamicTest> malformedJsonIsRejectedBeforeBusinessActions() {
        return documented.entrySet().stream()
                .filter(entry -> entry.getValue().has("requestBody"))
                .map(entry -> DynamicTest.dynamicTest(entry.getKey().toString(), () -> {
                    var route = entry.getKey();
                    var operation = entry.getValue();
                    assertThat(operation.path("responses").has("400")).isTrue();
                    var bearer = credentials.get(
                            Permission.valueOf(operation.path("x-permission").asString()));
                    var path =
                            route.path.replaceAll("\\{[^}]+}", UUID.randomUUID().toString());
                    client.perform(request(HttpMethod.valueOf(route.verb), path)
                                    .header("Authorization", bearer)
                                    .header("Idempotency-Key", UUID.randomUUID().toString())
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{"))
                            .andExpect(status().isBadRequest());
                }))
                .toList();
    }

    @BeforeAll
    void load() throws IOException {
        var options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        var yaml = new Yaml(new SafeConstructor(options));
        Map<String, Object> spec = yaml.load(Files.readString(Path.of("docs/openapi.yaml")));
        contract = new OpenApiSchema(json.valueToTree(spec));
        assertThat(spec.get("security")).isEqualTo(List.of(Map.of("bearer", List.of())));
        contract.spec()
                .path("paths")
                .properties()
                .forEach(path -> path.getValue()
                        .properties()
                        .forEach(operation -> documented.put(
                                new Route(operation.getKey().toUpperCase(Locale.ROOT), PREFIX + path.getKey()),
                                operation.getValue())));
        db.useHandle(
                h -> h.execute(
                        "INSERT INTO mention(x_account_id,id,author_id,text,language,addresses_bot,received_at) VALUES ('','9001','9002','A question','ENGLISH',1,1)"));
        mvc.getHandlerMethods().forEach((mapping, handler) -> {
            for (String path : mapping.getPatternValues()) {
                if (!path.startsWith("/api/")) continue;
                assertThat(mapping.getMethodsCondition().getMethods()).as(path).isNotEmpty();
                for (var method : mapping.getMethodsCondition().getMethods()) {
                    var route = new Route(method.name(), path);
                    assertThat(actual.put(route, handler)).as(route.toString()).isNull();
                }
            }
        });
        for (var permission : Permission.values()) {
            var issue = keys.create(
                    ManageKeys.Actor.operator("contract"),
                    "contract-" + permission,
                    Set.of(permission),
                    Instant.now().plusSeconds(1200));
            credentials.put(permission, "Bearer " + issue.secret());
            if (permission == Permission.READ) chat = chats.create(issue.key().actorName(), false);
        }
    }

    @Test
    void documentsEveryRegisteredOperationExactlyOnce() {
        assertThat(documented.keySet()).containsExactlyInAnyOrderElementsOf(actual.keySet());
        assertThat(documented.values())
                .extracting(op -> op.path("operationId").asString(null))
                .doesNotContainNull()
                .doesNotHaveDuplicates();
    }

    @Test
    void requiresPreciselyTheDocumentedPermissionForEachRoute() throws Exception {
        for (var entry : documented.entrySet()) {
            var route = entry.getKey();
            var required =
                    Permission.valueOf(entry.getValue().path("x-permission").asString());
            var responses = entry.getValue().path("responses");
            assertThat(responses.propertyNames()).as(route.toString()).contains("401", "403");
            check(route, null, 401);
            for (var permission : Permission.values()) {
                check(route, permission, permission == required ? 204 : 403);
            }
        }
    }

    /** Exercise the real key store and filters, stopping before any business action or network call. */
    private void check(Route route, Permission permission, int expected) throws Exception {
        var path = route.path.replaceAll("\\{[^}]+}", "1");
        var request = new MockHttpServletRequest(route.verb, path);
        request.setServletPath(path);
        if (permission != null) request.addHeader("Authorization", credentials.get(permission));
        var response = new MockHttpServletResponse();
        security.doFilter(request, response, (req, res) -> response.setStatus(204));
        assertThat(response.getStatus()).as("%s with %s", route, permission).isEqualTo(expected);
    }
}
