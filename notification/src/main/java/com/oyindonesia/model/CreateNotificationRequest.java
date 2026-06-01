package com.oyindonesia.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.Getter;

@Getter
public class CreateNotificationRequest {

    @Positive(message = "must be greater than 0")
    private Long orderId;

    @NotBlank(message = "must not be blank")
    private String message;

    @NotBlank(message = "must not be blank")
    private String channel;
}
