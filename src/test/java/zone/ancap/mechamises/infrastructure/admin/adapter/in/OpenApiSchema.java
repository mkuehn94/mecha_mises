package zone.ancap.mechamises.infrastructure.admin.adapter.in;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Parameter;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.core.ResolvableType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.HandlerMethod;
import tools.jackson.databind.JsonNode;

/** Compare the Spring handler's declared wire contract with the resolved OpenAPI schemas. */
record OpenApiSchema(JsonNode spec) {
    record ParameterKey(String location, String name, boolean required) {}

    void verify(HandlerMethod handler, JsonNode operation) {
        Map<ParameterKey, Type> parameters = new HashMap<>();
        Type body = void.class;
        for (var p : handler.getMethod().getParameters()) {
            if (p.isAnnotationPresent(RequestBody.class)) {
                body = p.getParameterizedType();
                assertThat(operation.at("/requestBody/required").asBoolean(false))
                        .isEqualTo(p.getAnnotation(RequestBody.class).required());
            } else describe(p, parameters);
        }
        for (var entry : operation.path("parameters")) {
            var key = new ParameterKey(
                    entry.path("in").asString(),
                    entry.path("name").asString(),
                    entry.path("required").asBoolean(false));
            var type = parameters.remove(key);
            assertThat(type).as(key.toString()).isNotNull();
            check(key.name(), ResolvableType.forType(type), entry.path("schema"));
        }
        assertThat(parameters).isEmpty();
        payload("request", body, operation.path("requestBody"));
        ResponseStatus status = handler.getMethodAnnotation(ResponseStatus.class);
        String code = status == null ? "200" : String.valueOf(status.code().value());
        var responses = operation.path("responses");
        assertThat(responses.propertyNames()).contains(code);
        payload("response", handler.getMethod().getGenericReturnType(), responses.path(code));
    }

    private static void describe(Parameter p, Map<ParameterKey, Type> parameters) {
        if (p.isAnnotationPresent(ModelAttribute.class)) {
            for (var component : p.getType().getRecordComponents())
                parameters.put(new ParameterKey("query", component.getName(), false), component.getGenericType());
        }
        var header = p.getAnnotation(RequestHeader.class);
        if (header != null) parameters.put(new ParameterKey("header", header.value(), header.required()), p.getType());
        var path = p.getAnnotation(PathVariable.class);
        if (path != null) parameters.put(new ParameterKey("path", p.getName(), path.required()), p.getType());
        var query = p.getAnnotation(RequestParam.class);
        if (query != null)
            parameters.put(
                    new ParameterKey(
                            "query",
                            p.getName(),
                            query.required() && query.defaultValue().equals(ValueConstants.DEFAULT_NONE)),
                    p.getType());
    }

    private void payload(String label, Type type, JsonNode envelope) {
        if (type == void.class) {
            assertThat(envelope.has("content")).as(label).isFalse();
            return;
        }
        var schema = envelope.at("/content/application~1json/schema");
        assertThat(schema.isMissingNode()).as(label).isFalse();
        check(label, ResolvableType.forType(type), schema);
    }

    private void check(String label, ResolvableType type, JsonNode raw) {
        var schema = resolve(raw);
        var clazz = type.toClass();
        if (clazz == Object.class) {
            checkWikiResult(schema);
            return;
        }
        var expected = kind(clazz);
        var jsonType = schema.path("type");
        if (jsonType.isArray()) jsonType = jsonType.get(0);
        assertThat(jsonType.asString("")).as(label + " " + type).isEqualTo(expected);
        if (clazz.isRecord()) recordFields(label, clazz, schema.path("properties"));
        if (Collection.class.isAssignableFrom(clazz)) check(label + "[]", type.getGeneric(0), schema.path("items"));
        if (Map.class.isAssignableFrom(clazz)) mapFields(label, type, schema);
        if (clazz.isEnum() && schema.has("enum"))
            assertThat(schema.path("enum").values().stream()
                            .map(JsonNode::asString)
                            .toList())
                    .as(label)
                    .isNotEmpty()
                    .isSubsetOf(names(clazz));
    }

    // The wiki probe returns a different JSON value for each selected tool.
    private void checkWikiResult(JsonNode schema) {
        var choices = schema.path("anyOf");
        assertThat(choices.size()).isEqualTo(4);
        check(
                "wiki settings",
                ResolvableType.forClassWithGenerics(
                        List.class,
                        zone.ancap.mechamises.infrastructure.knowledge.adapter.in.WikiController.Summary.class),
                choices.get(0));
        check("wiki tools", ResolvableType.forClassWithGenerics(List.class, String.class), choices.get(1));
        var hit = new zone.ancap.mechamises.domain.knowledge.SearchHit("p", "title", "h", "text", 1.0);
        var actual = new tools.jackson.databind.json.JsonMapper().valueToTree(hit);
        var properties = resolve(choices.at("/2/items")).path("properties");
        assertThat(properties.propertyNames()).containsExactlyInAnyOrderElementsOf(actual.propertyNames());
        check("wiki page", ResolvableType.forClass(String.class), choices.get(3));
    }

    void validate(String path, JsonNode value, JsonNode raw) {
        var schema = resolve(raw);
        if (value.isNull()) {
            assertThat(raw.at("/anyOf/1/type").asString("").equals("null")
                            || schema.at("/type/1").asString("").equals("null"))
                    .as(path + " must allow null")
                    .isTrue();
            return;
        }
        var type = schema.path("type");
        String expected = type.isArray() ? type.get(0).asString() : type.asString();
        switch (expected) {
            case "object" -> validateFields(path, value, schema);
            case "array" -> {
                assertThat(value.isArray()).as(path).isTrue();
                value.forEach(item -> validate(path + "[]", item, schema.path("items")));
            }
            case "boolean" -> assertThat(value.isBoolean()).as(path).isTrue();
            case "integer" -> assertThat(value.isIntegralNumber()).as(path).isTrue();
            case "number" -> assertThat(value.isNumber()).as(path).isTrue();
            case "string" -> assertThat(value.isString()).as(path).isTrue();
            default -> throw new AssertionError(path + " unsupported schema " + schema);
        }
        if (schema.has("enum"))
            assertThat(schema.path("enum").values()).as(path).contains(value);
    }

    private void validateFields(String path, JsonNode value, JsonNode schema) {
        assertThat(value.isObject()).as(path).isTrue();
        var fields = schema.path("properties");
        if (!schema.has("additionalProperties"))
            assertThat(value.propertyNames()).as(path).containsExactlyInAnyOrderElementsOf(fields.propertyNames());
        for (var field : value.properties()) {
            String key = field.getKey();
            var child = fields.has(key) ? fields.path(key) : schema.path("additionalProperties");
            validate(path + "." + key, field.getValue(), child);
        }
    }

    private JsonNode resolve(JsonNode node) {
        if (node.has("$ref")) return spec.at(node.path("$ref").asString().substring(1));
        if (node.path("anyOf").size() == 2) return resolve(node.at("/anyOf/0"));
        return node;
    }

    private void recordFields(String label, Class<?> clazz, JsonNode properties) {
        var fields = clazz.getRecordComponents();
        assertThat(properties.propertyNames())
                .as(label + " " + clazz.getName())
                .containsExactlyInAnyOrderElementsOf(
                        Arrays.stream(fields).map(f -> f.getName()).toList());
        for (var field : fields)
            check(
                    label + "." + field.getName(),
                    ResolvableType.forType(field.getGenericType()),
                    properties.path(field.getName()));
    }

    private void mapFields(String label, ResolvableType type, JsonNode schema) {
        if (schema.has("additionalProperties")) {
            check(label + "[]", type.getGeneric(1), schema.path("additionalProperties"));
            return;
        }
        var properties = schema.path("properties");
        assertThat(properties.propertyNames())
                .as(label)
                .containsExactlyInAnyOrderElementsOf(names(type.getGeneric(0).toClass()));
        properties.forEach(value -> check(label, type.getGeneric(1), value));
    }

    private static List<String> names(Class<?> clazz) {
        return Arrays.stream(clazz.getEnumConstants()).map(Object::toString).toList();
    }

    private static String kind(Class<?> type) {
        if (type.isRecord() || Map.class.isAssignableFrom(type)) return "object";
        if (Collection.class.isAssignableFrom(type)) return "array";
        if (type == Boolean.class || type == boolean.class) return "boolean";
        if (type == BigDecimal.class || type == Double.class || type == double.class) return "number";
        if (Number.class.isAssignableFrom(type) || type.isPrimitive()) return "integer";
        return "string";
    }
}
