package com.smarturl.common;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.persistence.EntityNotFoundException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;

class ApiExceptionHandlerTest {
    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void unexpectedErrorsReturnSanitizedInternalServerError() {
        ResponseEntity<Map<String, String>> response =
                handler.unexpected(new IllegalStateException("sensitive database detail"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals("An unexpected error occurred. Please try again.", response.getBody().get("message"));
    }

    @Test
    void unreadableRequestBodiesReturnBadRequest() {
        ResponseEntity<Map<String, String>> response =
                handler.invalidRequestBody(new HttpMessageNotReadableException("malformed request", (Throwable) null));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Request body is invalid.", response.getBody().get("message"));
    }

    @Test
    void missingResourceWithoutMessageReturnsSafeNotFoundResponse() {
        ResponseEntity<Map<String, String>> response = handler.notFound(new EntityNotFoundException());

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("Requested resource was not found.", response.getBody().get("message"));
    }

    @Test
    void missingResourceKeepsItsSpecificMessage() {
        ResponseEntity<Map<String, String>> response =
                handler.notFound(new EntityNotFoundException("Link not found."));

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("Link not found.", response.getBody().get("message"));
    }
}
