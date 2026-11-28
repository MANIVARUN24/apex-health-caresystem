package com.apexcare.appointment.client;

import com.apexcare.appointment.exception.DuplicateResourceException;
import com.apexcare.appointment.exception.InvalidAppointmentOperationException;
import com.apexcare.appointment.exception.ResourceNotFoundException;
import com.apexcare.appointment.exception.ServiceUnavailableException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.Response;
import feign.codec.ErrorDecoder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class CustomFeignErrorDecoder implements ErrorDecoder {

    private final ErrorDecoder defaultDecoder = new Default();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public Exception decode(String methodKey, Response response) {
        String message = null;
        try {
            if (response.body() != null) {
                String body = new String(response.body().asInputStream().readAllBytes(), StandardCharsets.UTF_8);
                JsonNode node = objectMapper.readTree(body);
                if (node.has("message")) {
                    message = node.get("message").asText();
                }
            }
        } catch (Exception ignored) {
        }

        if (message == null || message.isBlank()) {
            message = "Downstream service error [Status: " + response.status() + "]";
        }

        return switch (response.status()) {
            case 400 -> new InvalidAppointmentOperationException(message);
            case 401 -> new AuthenticationException(message) {};
            case 403 -> new AccessDeniedException(message);
            case 404 -> new ResourceNotFoundException(message);
            case 409 -> new DuplicateResourceException(message);
            case 503 -> new ServiceUnavailableException(message);
            default -> defaultDecoder.decode(methodKey, response);
        };
    }
}
