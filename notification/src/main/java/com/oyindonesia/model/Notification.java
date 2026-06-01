package com.oyindonesia.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class Notification {

    private Long id;
    private Long orderId;
    private String message;
    private String channel;
    private Instant createdAt;
}
