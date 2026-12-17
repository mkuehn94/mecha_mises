package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import tools.jackson.databind.json.JsonMapper;
import zone.ancap.mechamises.application.admin.service.ManageKeys;
import zone.ancap.mechamises.domain.admin.ApiKey.Permission;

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

    final Map<Route, HandlerMethod> actual = new LinkedHashMap<>();
    final Map<Route, Map<String, Object>> documented = new LinkedHashMap<>();
    final Map<Permission, String> credentials = new EnumMap<>(Permission.class);

    private OpenApiSchema contract;
    private final JsonMapper json = new JsonMapper();

    @TestFactory
    List<DynamicTest> requestAndResponseContracts() {
        return actual.entrySet().stream()
                .map(entry -> DynamicTest.dynamicTest(
                        entry.getKey().toString(),
                        () -> contract.verify(entry.getValue(), json.valueToTree(documented.get(entry.getKey())))))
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
        Map<String, Map<String, Map<String, Object>>> paths =
                (Map<String, Map<String, Map<String, Object>>>) spec.get("paths");
        paths.forEach((path, verbs) -> verbs.forEach(
                (verb, op) -> documented.put(new Route(verb.toUpperCase(Locale.ROOT), PREFIX + path), op)));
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
        }
    }

    @Test
    void documentsEveryRegisteredOperationExactlyOnce() {
        assertThat(documented.keySet()).containsExactlyInAnyOrderElementsOf(actual.keySet());
        assertThat(documented.values())
                .extracting(op -> op.get("operationId"))
                .doesNotContainNull()
                .doesNotHaveDuplicates();
    }

    @Test
    void requiresPreciselyTheDocumentedPermissionForEachRoute() throws Exception {
        for (var entry : documented.entrySet()) {
            var route = entry.getKey();
            var required = Permission.valueOf((String) entry.getValue().get("x-permission"));
            var responses = (Map<?, ?>) entry.getValue().get("responses");
            assertThat(responses.keySet().stream().map(Object::toString).toList())
                    .as(route.toString())
                    .contains("401", "403");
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
