package com.oyindonesia.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssertionUtilsTest {

    private static void assertPasses(Object expected, Object actual) {
        assertDoesNotThrow(() -> AssertionUtils.assertValuesEqual("field", expected, actual));
    }

    private static void assertFails(Object expected, Object actual) {
        assertThrows(AssertionError.class, () -> AssertionUtils.assertValuesEqual("field", expected, actual));
    }

    @Nested
    @DisplayName("literal comparison")
    class Literals {

        @Test
        void comparesNumbersByValueAcrossTypes() {
            assertPasses(2, 2.0);
            assertPasses(2.0, 2);
            assertPasses(2, "2");
            assertPasses(new java.math.BigDecimal("2.00"), 2);
        }

        @Test
        void comparesNonNumericValuesAsText() {
            assertPasses("Alice", "Alice");
            assertFails("Alice", "Bob");
        }

        @Test
        void treatsMismatchedNumbersAsFailure() {
            assertFails(2, 3);
        }
    }

    @Nested
    @DisplayName("presence operators")
    class Presence {

        @Test
        void ignoreSkipsTheFieldEntirely() {
            assertPasses(AssertionUtils.IGNORE, null);
            assertPasses(AssertionUtils.IGNORE, "anything");
        }

        @Test
        void notNullRequiresAValue() {
            assertPasses(AssertionUtils.NOT_NULL, "present");
            assertFails(AssertionUtils.NOT_NULL, null);
        }

        @Test
        void nullRequiresAbsence() {
            assertPasses(AssertionUtils.NULL, null);
            assertFails(AssertionUtils.NULL, "present");
        }

        @Test
        void onlyIgnoreAndNullTolerateAMissingField() {
            assertFalse(AssertionUtils.requiresPresence(AssertionUtils.IGNORE));
            assertFalse(AssertionUtils.requiresPresence(AssertionUtils.NULL));
            assertTrue(AssertionUtils.requiresPresence(AssertionUtils.NOT_NULL));
            assertTrue(AssertionUtils.requiresPresence("literal"));
        }
    }

    @Nested
    @DisplayName("text operators")
    class TextOperators {

        @Test
        void matchesAppliesARegex() {
            assertPasses("$MATCHES: [A-Z][a-z]+", "Alice");
            assertFails("$MATCHES: [0-9]+", "Alice");
        }

        @Test
        void containsChecksSubstrings() {
            assertPasses("$CONTAINS: ice", "Alice");
            assertFails("$CONTAINS: bob", "Alice");
        }

        @Test
        void startsWithAndEndsWith() {
            assertPasses("$STARTS_WITH: Ali", "Alice");
            assertFails("$STARTS_WITH: lic", "Alice");
            assertPasses("$ENDS_WITH: ice", "Alice");
            assertFails("$ENDS_WITH: Ali", "Alice");
        }
    }

    @Nested
    @DisplayName("numeric operators")
    class NumericOperators {

        @Test
        void greaterThan() {
            assertPasses("$GT: 5", 6);
            assertFails("$GT: 5", 5);
        }

        @Test
        void greaterThanOrEqual() {
            assertPasses("$GTE: 5", 5);
            assertFails("$GTE: 5", 4);
        }

        @Test
        void lessThan() {
            assertPasses("$LT: 5", 4);
            assertFails("$LT: 5", 5);
        }

        @Test
        void lessThanOrEqual() {
            assertPasses("$LTE: 5", 5);
            assertFails("$LTE: 5", 6);
        }

        @Test
        void comparisonAgainstNonNumberFails() {
            assertFails("$GT: 5", "not a number");
        }

        @Test
        void gteIsNotMisreadAsGt() {
            // The dispatcher must test the longer prefix first, or "$GTE: 5" would be
            // parsed as "$GT:" with an operand of "E: 5".
            assertPasses("$GTE: 5", 5);
        }
    }

    @Nested
    @DisplayName("set and size operators")
    class SetOperators {

        @Test
        void oneOfAcceptsAnyAlternative() {
            assertPasses("$ONE_OF: email|sms|amqp", "sms");
            assertFails("$ONE_OF: email|sms", "push");
        }

        @Test
        void oneOfComparesNumbersByValue() {
            assertPasses("$ONE_OF: 1|2|3", 2.0);
        }

        @Test
        void sizeCountsCollectionsMapsAndStrings() {
            assertPasses("$SIZE: 3", List.of("a", "b", "c"));
            assertPasses("$SIZE: 1", Map.of("k", "v"));
            assertPasses("$SIZE: 5", "Alice");
            assertFails("$SIZE: 2", List.of("a", "b", "c"));
        }
    }

    @Test
    @DisplayName("an unrecognised $ string is compared literally rather than silently passing")
    void unknownOperatorIsComparedLiterally() {
        assertPasses("$UNKNOWN", "$UNKNOWN");
        assertFails("$UNKNOWN", "something else");
    }
}
