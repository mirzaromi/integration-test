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
        List<String> errors = validator.validate(TestFixtures.validCreateNotificationRequest());
        assertTrue(errors.isEmpty());
    }

    @Test
    void validate_nullRequest_returnsError() {
        List<String> errors = validator.validate(null);
        assertFalse(errors.isEmpty());
    }

    @Test
    void validate_blankMessage_returnsError() {
        var request = TestFixtures.gson().fromJson(
                """
                        {
                          "orderId": 1,
                          "message": "   ",
                          "channel": "email"
                        }
                        """,
                com.oyindonesia.model.CreateNotificationRequest.class
        );

        List<String> errors = validator.validate(request);
        assertFalse(errors.isEmpty());
    }
}
