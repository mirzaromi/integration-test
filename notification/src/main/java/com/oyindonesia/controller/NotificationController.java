package com.oyindonesia.controller;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.oyindonesia.dto.ErrorResponse;
import com.oyindonesia.dto.NotificationResponse;
import com.oyindonesia.dto.ValidationErrorResponse;
import com.oyindonesia.exception.ServiceException;
import com.oyindonesia.exception.ValidationException;
import com.oyindonesia.model.CreateNotificationRequest;
import com.oyindonesia.model.Notification;
import com.oyindonesia.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import spark.Request;
import spark.Response;

import static spark.Spark.halt;
import static spark.Spark.post;

@Singleton
public class NotificationController {

    private static final Logger log = LoggerFactory.getLogger(NotificationController.class);

    private final NotificationService notificationService;
    private final Gson gson;

    @Inject
    public NotificationController(NotificationService notificationService, Gson gson) {
        this.notificationService = notificationService;
        this.gson = gson;
    }

    public void registerRoutes() {
        post("/notifications", (request, response) -> gson.toJson(createNotification(request, response)));
        log.info("Registered POST /notifications");
    }

    /**
     * Handles POST /notifications. Public so unit tests can call it without starting Spark.
     */
    public NotificationResponse createNotification(Request request, Response response) {
        response.type("application/json");
        log.debug("Request body: {}", request.body());

        CreateNotificationRequest body;
        try {
            body = gson.fromJson(request.body(), CreateNotificationRequest.class);
        } catch (JsonSyntaxException e) {
            log.warn("Invalid JSON body for POST /notifications", e);
            halt(400, gson.toJson(new ErrorResponse("invalid JSON body")));
            return null;
        }

        try {
            log.info("Creating notification: orderId={}, channel={}",
                    body != null ? body.getOrderId() : null,
                    body != null ? body.getChannel() : null);

            Notification notification = notificationService.createNotification(body);
            response.status(201);
            log.info("Notification created: id={}", notification.getId());
            return NotificationResponse.from(notification);
        } catch (ValidationException e) {
            log.warn("Validation failed for POST /notifications: {}", e.getErrors());
            halt(400, gson.toJson(new ValidationErrorResponse(e.getErrors())));
            return null;
        } catch (ServiceException e) {
            log.error("Failed to create notification", e);
            halt(500, gson.toJson(new ErrorResponse(e.getMessage())));
            return null;
        } catch (Exception e) {
            log.error("Unexpected error in POST /notifications", e);
            halt(500, gson.toJson(new ErrorResponse(e.getMessage())));
            return null;
        }
    }
}
