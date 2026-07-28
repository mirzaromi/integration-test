package com.oyindonesia.support.engine;

/** The status and body of one HTTP call made by a scenario step. */
public record HttpExchange(int status, String body) {
}
