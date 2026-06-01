package com.oyindonesia.validation;

import com.oyindonesia.support.TestFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JakartaRequestValidatorTest {

    private final JakartaRequestValidator validator = new JakartaRequestValidator();

    @Test
    void validate_validRequest_returnsEmpty() {
        List<String> errors = validator.validate(TestFixtures.validCreateOrderRequest());
        assertTrue(errors.isEmpty());
    }

    @Test
    void validate_nullRequest_returnsError() {
        List<String> errors = validator.validate(null);
        assertFalse(errors.isEmpty());
        assertTrue(errors.get(0).contains("required"));
    }

    @Test
    void validate_invalidQuantity_returnsError() {
        var request = TestFixtures.gson().fromJson(
                """
                        {
                          "customerName": "Alice",
                          "item": "Coffee",
                          "quantity": 0
                        }
                        """,
                com.oyindonesia.model.CreateOrderRequest.class
        );

        List<String> errors = validator.validate(request);
        assertFalse(errors.isEmpty());
    }
}
