package com.oyindonesia.support;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.oyindonesia.support.engine.HttpExchange;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResponseContextTest {

    private static ResponseContext withResponse(String json) {
        ResponseContext context = new ResponseContext();
        context.addResponse(0, json);
        return context;
    }

    @Test
    @DisplayName("resolves a top-level field")
    void resolvesTopLevelField() {
        ResponseContext context = withResponse("{\"id\": 7, \"customerName\": \"Alice\"}");

        assertEquals("Alice", context.resolve("$response.customerName"));
        assertEquals(7.0, context.resolve("$response.id"));
    }

    @Test
    @DisplayName("resolves a field nested inside an object")
    void resolvesNestedField() {
        ResponseContext context = withResponse("{\"address\": {\"city\": \"Jakarta\"}}");

        assertEquals("Jakarta", context.resolve("$response.address.city"));
    }

    @Test
    @DisplayName("indexes into an array and keeps descending")
    void resolvesArrayElement() {
        ResponseContext context = withResponse(
                "{\"items\": [{\"sku\": \"A1\"}, {\"sku\": \"B2\"}]}");

        assertEquals("A1", context.resolve("$response.items[0].sku"));
        assertEquals("B2", context.resolve("$response.items[1].sku"));
    }

    @Test
    @DisplayName("an out-of-range index or missing field resolves to null rather than throwing")
    void missingPathsResolveToNull() {
        ResponseContext context = withResponse("{\"items\": [{\"sku\": \"A1\"}]}");

        assertNull(context.resolve("$response.items[5].sku"));
        assertNull(context.resolve("$response.nope"));
        assertNull(context.resolve("$response.items[0].nope"));
    }

    @Test
    @DisplayName("addresses an earlier step by index, with or without the 'response' segment")
    void resolvesByStepIndex() {
        ResponseContext context = new ResponseContext();
        context.addResponse(0, "{\"id\": 1}");
        context.addResponse(1, "{\"id\": 2}");

        assertEquals(1.0, context.resolve("$step[0].response.id"));
        assertEquals(1.0, context.resolve("$step[0].id"));
        assertEquals(2.0, context.resolve("$step[1].response.id"));
        // Bare `$response` always means the most recent step.
        assertEquals(2.0, context.resolve("$response.id"));
    }

    @Test
    @DisplayName("assertion operators are passed through, not mistaken for paths")
    void operatorsArePassedThrough() {
        // Regression: these all begin with '$' and were previously resolved as paths,
        // which turned every one of them into null before the assertion layer saw it.
        ResponseContext context = withResponse("{\"id\": 7}");

        assertEquals("$IGNORE", context.resolve("$IGNORE"));
        assertEquals("$NOT_NULL", context.resolve("$NOT_NULL"));
        assertEquals("$NULL", context.resolve("$NULL"));
        assertEquals("$MATCHES: [0-9]+", context.resolve("$MATCHES: [0-9]+"));
        assertEquals("$GT: 5", context.resolve("$GT: 5"));
    }

    @Test
    @DisplayName("substitutes placeholders inside a larger string")
    void resolvesTemplates() {
        ResponseContext context = withResponse("{\"id\": 42}");

        assertEquals("order:42", context.resolveTemplate("order:$response.id"));
        assertEquals("/orders/42/items", context.resolveTemplate("/orders/$response.id/items"));
    }

    @Test
    @DisplayName("renders whole numbers without a decimal point")
    void rendersWholeNumbersIntegrally() {
        ResponseContext context = withResponse("{\"id\": 999}");

        // JSON numbers parse as doubles; "order:999.0" would miss the cache key entirely.
        assertEquals("order:999", context.resolveTemplate("order:$response.id"));
    }

    @Test
    @DisplayName("leaves a string alone when it contains no placeholder")
    void leavesPlainStringsAlone() {
        ResponseContext context = withResponse("{\"id\": 1}");

        assertEquals("/orders", context.resolveTemplate("/orders"));
        assertNull(context.resolveTemplate(null));
    }

    @Test
    @DisplayName("a lone placeholder in a JSON body keeps the referenced value's type")
    void resolveDeepPreservesTypes() {
        ResponseContext context = withResponse("{\"id\": 42, \"customerName\": \"Alice\"}");
        JsonObject body = JsonParser.parseString(
                "{\"orderId\": \"$response.id\", \"note\": \"for $response.customerName\"}").getAsJsonObject();

        JsonObject resolved = context.resolveDeep(body).getAsJsonObject();

        // A whole placeholder adopts the value's type, so the service receives a number.
        assertTrue(resolved.get("orderId").getAsJsonPrimitive().isNumber());
        assertEquals(42, resolved.get("orderId").getAsInt());
        // An embedded placeholder is substituted textually.
        assertEquals("for Alice", resolved.get("note").getAsString());
    }

    @Test
    @DisplayName("resolves placeholders throughout nested objects and arrays")
    void resolveDeepWalksTheWholeTree() {
        ResponseContext context = withResponse("{\"id\": 7}");
        JsonObject body = JsonParser.parseString(
                "{\"lines\": [{\"orderId\": \"$response.id\"}], \"meta\": {\"ref\": \"$response.id\"}}")
                .getAsJsonObject();

        JsonObject resolved = context.resolveDeep(body).getAsJsonObject();

        assertEquals(7, resolved.getAsJsonArray("lines").get(0).getAsJsonObject().get("orderId").getAsInt());
        assertEquals(7, resolved.getAsJsonObject("meta").get("ref").getAsInt());
    }

    @Test
    @DisplayName("records status alongside body so the HTTP assertion can read both")
    void recordsExchange() {
        ResponseContext context = new ResponseContext();
        context.recordExchange(0, new HttpExchange(201, "{\"id\": 3}"));

        assertEquals(201, context.lastExchange().status());
        assertEquals(3.0, context.resolve("$response.id"));
        assertSame(context.lastExchange(), context.exchangeAt(0));
    }

    @Test
    @DisplayName("a non-JSON body is recorded without failing the step")
    void toleratesNonJsonBodies() {
        ResponseContext context = new ResponseContext();
        context.recordExchange(0, new HttpExchange(500, "<html>Internal Server Error</html>"));

        // The status is still assertable; only path references become unavailable.
        assertEquals(500, context.lastExchange().status());
        assertNull(context.resolve("$response.id"));
    }
}
