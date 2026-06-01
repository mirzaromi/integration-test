package com.oyindonesia.validation;

import com.google.inject.Singleton;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import java.util.List;
import java.util.stream.Collectors;

@Singleton
public class JakartaRequestValidator implements RequestValidator {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Override
    public List<String> validate(Object target) {
        if (target == null) {
            return List.of("request body is required");
        }
        return validator.validate(target).stream()
                .map(this::formatViolation)
                .collect(Collectors.toList());
    }

    private String formatViolation(ConstraintViolation<?> violation) {
        return violation.getPropertyPath() + " " + violation.getMessage();
    }
}
