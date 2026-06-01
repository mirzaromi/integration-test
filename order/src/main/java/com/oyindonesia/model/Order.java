package com.oyindonesia.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class Order {

    private Long id;
    private String customerName;
    private String item;
    private int quantity;
    private Instant createdAt;
}
