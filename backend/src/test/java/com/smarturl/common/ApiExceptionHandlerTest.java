package com.smarturl.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.EntityNotFoundException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.web.MockHttpServletRequest;

class ApiExceptionHandlerTest {
    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void unexpectedErrorsReturnSanitizedInternalServerError(CapturedOutput output) {
        String sensitiveDetail = "sensitive database detail";
        ResponseEntity<Map<String, String>> response =
                handler.unexpected(
                        new IllegalStateException(sensitiveDetail),
                        new MockHttpServletRequest("POST", "/api/auth/login"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals("An unexpected error occurred. Please try again.", response.getBody().get("message"));
        assertTrue(output.getOut().contains("method=POST"));
        assertTrue(output.getOut().contains("exceptionType=java.lang.IllegalStateException"));
        assertFalse(output.getOut().contains(sensitiveDetail));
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
