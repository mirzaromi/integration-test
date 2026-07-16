package com.oyindonesia.controller;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.oyindonesia.dto.ErrorResponse;
import com.oyindonesia.dto.OrderResponse;
import com.oyindonesia.dto.ValidationErrorResponse;
import com.oyindonesia.exception.ServiceException;
import com.oyindonesia.exception.ValidationException;
import com.oyindonesia.model.CreateOrderRequest;
import com.oyindonesia.model.Order;
import com.oyindonesia.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import spark.Request;
import spark.Response;

import static spark.Spark.get;
import static spark.Spark.halt;
import static spark.Spark.post;

@Singleton
public class OrderController {

    private static final Logger log = LoggerFactory.getLogger(OrderController.class);

    private final OrderService orderService;
    private final Gson gson;

    @Inject
    public OrderController(OrderService orderService, Gson gson) {
        this.orderService = orderService;
        this.gson = gson;
    }

    public void registerRoutes() {
        post("/orders", (request, response) -> gson.toJson(createOrder(request, response)));
        get("/orders/:id", (request, response) -> gson.toJson(getOrder(request, response)));
        log.info("Registered POST /orders and GET /orders/:id");
    }

    /**
     * Handles POST /orders. Public so unit tests can call it without starting Spark.
     * Spark's route lambda serializes the returned {@link OrderResponse} to JSON.
     */
    public OrderResponse createOrder(Request request, Response response) {
        response.type("application/json");
        log.debug("Request body: {}", request.body());

        CreateOrderRequest body;
        try {
            body = gson.fromJson(request.body(), CreateOrderRequest.class);
        } catch (JsonSyntaxException e) {
            log.warn("Invalid JSON body for POST /orders", e);
            halt(400, gson.toJson(new ErrorResponse("invalid JSON body")));
            return null;
        }

        try {
            log.info("Creating order: customer={}, item={}, quantity={}",
                    body != null ? body.getCustomerName() : null,
                    body != null ? body.getItem() : null,
                    body != null ? body.getQuantity() : null);

            Order order = orderService.createOrder(body);
            response.status(201);
            log.info("Order created: id={}", order.getId());
            return OrderResponse.from(order);
        } catch (ValidationException e) {
            log.warn("Validation failed for POST /orders: {}", e.getErrors());
            halt(400, gson.toJson(new ValidationErrorResponse(e.getErrors())));
            return null;
        } catch (ServiceException e) {
            log.error("Failed to create order", e);
            halt(500, gson.toJson(new ErrorResponse(e.getMessage())));
            return null;
        } catch (Exception e) {
            log.error("Unexpected error in POST /orders", e);
            halt(500, gson.toJson(new ErrorResponse(e.getMessage())));
            return null;
        }
    }

    public OrderResponse getOrder(Request request, Response response) {
        response.type("application/json");
        long id;
        try {
            id = Long.parseLong(request.params(":id"));
        } catch (NumberFormatException e) {
            halt(400, gson.toJson(new ErrorResponse("invalid order ID format")));
            return null;
        }

        try {
            Order order = orderService.getOrder(id);
            if (order == null) {
                halt(404, gson.toJson(new ErrorResponse("order not found")));
                return null;
            }
            response.status(200);
            return OrderResponse.from(order);
        } catch (Exception e) {
            log.error("Failed to get order", e);
            halt(500, gson.toJson(new ErrorResponse(e.getMessage())));
            return null;
        }
    }
}
