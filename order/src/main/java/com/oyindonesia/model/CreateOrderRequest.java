package com.oyindonesia.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;

@Getter
public class CreateOrderRequest {

    @NotBlank(message = "must not be blank")
    private String customerName;

    @NotBlank(message = "must not be blank")
    private String item;

    @NotNull(message = "must not be null")
    @Positive(message = "must be greater than 0")
    private Integer quantity;
}
