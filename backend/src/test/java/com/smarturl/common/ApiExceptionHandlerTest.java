package com.smarturl.common;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
}
