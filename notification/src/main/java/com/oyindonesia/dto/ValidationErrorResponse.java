package com.oyindonesia.dto;

import java.util.List;

public record ValidationErrorResponse(List<String> errors) {
}
