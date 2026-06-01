package com.oyindonesia.validation;

import java.util.List;

public interface RequestValidator {

    List<String> validate(Object target);
}
