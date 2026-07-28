package com.oyindonesia.support;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.util.Arrays;
import java.util.Collection;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Compares one expected value against one actual value, for every backend.
 *
 * <p>An expected value is either a literal or an operator. Operators are strings
 * beginning with {@code $}; everything else is compared literally, with numbers
 * compared by value so that {@code 2}, {@code 2.0} and {@code "2"} agree.</p>
 *
 * <table>
 *   <caption>Supported operators</caption>
 *   <tr><td>{@code $IGNORE}</td><td>field is not checked at all</td></tr>
 *   <tr><td>{@code $NOT_NULL}</td><td>present and non-null</td></tr>
 *   <tr><td>{@code $NULL}</td><td>absent or null</td></tr>
 *   <tr><td>{@code $MATCHES: <regex>}</td><td>matches the regular expression</td></tr>
 *   <tr><td>{@code $CONTAINS: <text>}</td><td>contains the substring</td></tr>
 *   <tr><td>{@code $STARTS_WITH: <text>}</td><td>starts with the text</td></tr>
 *   <tr><td>{@code $ENDS_WITH: <text>}</td><td>ends with the text</td></tr>
 *   <tr><td>{@code $GT: <n>} / {@code $GTE: <n>}</td><td>numerically greater than / or equal</td></tr>
 *   <tr><td>{@code $LT: <n>} / {@code $LTE: <n>}</td><td>numerically less than / or equal</td></tr>
 *   <tr><td>{@code $ONE_OF: a|b|c}</td><td>equals one of the alternatives</td></tr>
 *   <tr><td>{@code $SIZE: <n>}</td><td>collection, map or string has this many entries</td></tr>
 * </table>
 */
public final class AssertionUtils {

    public static final String IGNORE = "$IGNORE";
    public static final String NOT_NULL = "$NOT_NULL";
    public static final String NULL = "$NULL";

    private static final String MATCHES = "$MATCHES:";
    private static final String CONTAINS = "$CONTAINS:";
    private static final String STARTS_WITH = "$STARTS_WITH:";
    private static final String ENDS_WITH = "$ENDS_WITH:";
    private static final String GT = "$GT:";
    private static final String GTE = "$GTE:";
    private static final String LT = "$LT:";
    private static final String LTE = "$LTE:";
    private static final String ONE_OF = "$ONE_OF:";
    private static final String SIZE = "$SIZE:";

    private AssertionUtils() {
    }

    /**
     * Whether the field must exist for this expectation to be checkable.
     *
     * <p>Callers use this to emit a clear "response is missing field X" message before
     * comparing. {@code $IGNORE} and {@code $NULL} are the expectations that tolerate
     * an absent field.</p>
     */
    public static boolean requiresPresence(Object expected) {
        return !isIgnored(expected) && !NULL.equals(expected);
    }

    public static boolean isIgnored(Object expected) {
        return IGNORE.equals(expected);
    }

    /** Asserts that {@code actual} satisfies {@code expected}, throwing on mismatch. */
    public static void assertValuesEqual(String field, Object expected, Object actual) {
        if (isIgnored(expected)) {
            return;
        }
        if (NOT_NULL.equals(expected)) {
            assertNotNull(actual, "Field '" + field + "' was expected to be present and non-null");
            return;
        }
        if (NULL.equals(expected)) {
            assertNull(actual, "Field '" + field + "' was expected to be null but was '" + actual + "'");
            return;
        }

        if (expected instanceof String expectedText) {
            String trimmed = expectedText.trim();
            if (trimmed.startsWith("$") && applyOperator(field, trimmed, actual)) {
                return;
            }
        }

        assertLiteralEquals(field, expected, actual);
    }

    /**
     * Applies an operator expression, returning {@code false} when the string is not a
     * recognised operator and should therefore be compared literally.
     */
    private static boolean applyOperator(String field, String expression, Object actual) {
        if (expression.startsWith(MATCHES)) {
            String regex = operand(expression, MATCHES);
            assertTrue(String.valueOf(actual).matches(regex),
                    "Field '" + field + "': value '" + actual + "' does not match regex '" + regex + "'");
            return true;
        }
        if (expression.startsWith(CONTAINS)) {
            String needle = operand(expression, CONTAINS);
            assertTrue(String.valueOf(actual).contains(needle),
                    "Field '" + field + "': value '" + actual + "' does not contain '" + needle + "'");
            return true;
        }
        if (expression.startsWith(STARTS_WITH)) {
            String prefix = operand(expression, STARTS_WITH);
            assertTrue(String.valueOf(actual).startsWith(prefix),
                    "Field '" + field + "': value '" + actual + "' does not start with '" + prefix + "'");
            return true;
        }
        if (expression.startsWith(ENDS_WITH)) {
            String suffix = operand(expression, ENDS_WITH);
            assertTrue(String.valueOf(actual).endsWith(suffix),
                    "Field '" + field + "': value '" + actual + "' does not end with '" + suffix + "'");
            return true;
        }
        if (expression.startsWith(GTE)) {
            assertComparison(field, actual, operand(expression, GTE), ">=");
            return true;
        }
        if (expression.startsWith(GT)) {
            assertComparison(field, actual, operand(expression, GT), ">");
            return true;
        }
        if (expression.startsWith(LTE)) {
            assertComparison(field, actual, operand(expression, LTE), "<=");
            return true;
        }
        if (expression.startsWith(LT)) {
            assertComparison(field, actual, operand(expression, LT), "<");
            return true;
        }
        if (expression.startsWith(ONE_OF)) {
            String[] alternatives = operand(expression, ONE_OF).split("\\|");
            boolean matched = Arrays.stream(alternatives)
                    .map(String::trim)
                    .anyMatch(alternative -> valuesMatch(alternative, actual));
            assertTrue(matched, "Field '" + field + "': value '" + actual + "' is none of "
                    + Arrays.toString(alternatives));
            return true;
        }
        if (expression.startsWith(SIZE)) {
            String raw = operand(expression, SIZE);
            int expectedSize;
            try {
                expectedSize = Integer.parseInt(raw);
            } catch (NumberFormatException e) {
                return fail("Field '" + field + "': $SIZE expects an integer but got '" + raw + "'");
            }
            assertEquals(expectedSize, sizeOf(field, actual),
                    "Field '" + field + "': unexpected size of " + actual);
            return true;
        }
        return false;
    }

    private static void assertComparison(String field, Object actual, String bound, String operator) {
        BigDecimal expectedValue = toNumber(bound);
        if (expectedValue == null) {
            fail("Field '" + field + "': " + operator + " expects a number but got '" + bound + "'");
        }
        BigDecimal actualValue = toNumber(actual);
        assertNotNull(actualValue,
                "Field '" + field + "': expected a number to compare " + operator + " " + bound
                        + " but was '" + actual + "'");

        int comparison = actualValue.compareTo(expectedValue);
        boolean satisfied = switch (operator) {
            case ">" -> comparison > 0;
            case ">=" -> comparison >= 0;
            case "<" -> comparison < 0;
            case "<=" -> comparison <= 0;
            default -> false;
        };
        assertTrue(satisfied,
                "Field '" + field + "': expected " + operator + " " + bound + " but was " + actual);
    }

    private static int sizeOf(String field, Object actual) {
        if (actual instanceof Collection<?> collection) {
            return collection.size();
        }
        if (actual instanceof Map<?, ?> map) {
            return map.size();
        }
        if (actual instanceof CharSequence text) {
            return text.length();
        }
        if (actual != null && actual.getClass().isArray()) {
            return java.lang.reflect.Array.getLength(actual);
        }
        return fail("Field '" + field + "': $SIZE cannot be applied to " + actual);
    }

    private static void assertLiteralEquals(String field, Object expected, Object actual) {
        BigDecimal expectedNumber = toNumber(expected);
        BigDecimal actualNumber = toNumber(actual);
        if (expectedNumber != null && actualNumber != null) {
            assertEquals(0, expectedNumber.compareTo(actualNumber),
                    "Field '" + field + "': expected " + expected + " but was " + actual);
            return;
        }
        assertEquals(String.valueOf(expected), String.valueOf(actual),
                "Field '" + field + "': expected '" + expected + "' but was '" + actual + "'");
    }

    private static boolean valuesMatch(Object expected, Object actual) {
        BigDecimal expectedNumber = toNumber(expected);
        BigDecimal actualNumber = toNumber(actual);
        if (expectedNumber != null && actualNumber != null) {
            return expectedNumber.compareTo(actualNumber) == 0;
        }
        return String.valueOf(expected).equals(String.valueOf(actual));
    }

    /** Parses a value as a number, or returns {@code null} when it is not numeric. */
    private static BigDecimal toNumber(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        try {
            return new BigDecimal(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String operand(String expression, String prefix) {
        return expression.substring(prefix.length()).trim();
    }

    /**
     * Binds a value to a prepared statement, narrowing JSON's universal double back to
     * a long when it is integral so that {@code id = 7.0} still matches a bigint column.
     */
    public static void setSmartParameter(PreparedStatement ps, int index, Object value) throws Exception {
        if (value instanceof Double d && d == Math.floor(d) && !Double.isInfinite(d)) {
            ps.setLong(index, d.longValue());
            return;
        }
        if (value instanceof Float f && f == Math.floor(f) && !Float.isInfinite(f)) {
            ps.setLong(index, f.longValue());
            return;
        }
        ps.setObject(index, value);
    }
}
