package com.oyindonesia.support;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class AssertionUtils {

    public static void assertValuesEqual(String field, Object expected, Object actual) {
        if ("$IGNORE".equals(expected)) {
            return;
        }
        if ("$NOT_NULL".equals(expected)) {
            assertNotNull(actual, "Field '" + field + "' was expected to be not null");
            return;
        }
        if (expected instanceof String expStr && expStr.startsWith("$MATCHES: ")) {
            String regex = expStr.substring("$MATCHES: ".length());
            assertTrue(String.valueOf(actual).matches(regex),
                    "Field '" + field + "': value '" + actual + "' does not match regex '" + regex + "'");
            return;
        }

        try {
            BigDecimal exp = new BigDecimal(String.valueOf(expected)).stripTrailingZeros();
            BigDecimal act = new BigDecimal(String.valueOf(actual)).stripTrailingZeros();
            assertEquals(0, exp.compareTo(act),
                    "Field '" + field + "': expected " + expected + " but was " + actual);
        } catch (NumberFormatException e) {
            assertEquals(String.valueOf(expected), String.valueOf(actual),
                    "Field '" + field + "': expected '" + expected + "' but was '" + actual + "'");
        }
    }

    public static void setSmartParameter(PreparedStatement ps, int index, Object value) throws Exception {
        if (value instanceof Double d && d == Math.floor(d) && !Double.isInfinite(d)) {
            ps.setLong(index, d.longValue());
        } else {
            ps.setObject(index, value);
        }
    }
}
