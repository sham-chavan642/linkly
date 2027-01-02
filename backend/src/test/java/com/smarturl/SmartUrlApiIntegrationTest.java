package com.smarturl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("prod")
@TestPropertySource(properties = {
        "DB_URL=jdbc:h2:mem:smarturl-integration;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "DB_USERNAME=sa",
        "DB_PASSWORD=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "JWT_SECRET=smarturl-integration-secret-with-more-than-32-bytes",
        "PUBLIC_BASE_URL=http://localhost",
        "FRONTEND_ORIGIN=http://localhost:5173"
})
class SmartUrlApiIntegrationTest {
    @Autowired private TestRestTemplate restTemplate;
    @Autowired private MockMvc mockMvc;
    @LocalServerPort private int port;

    @Test
    @SuppressWarnings("unchecked")
    void exposesHealthProbesWithoutHealthDetails() {
        for (String endpoint : List.of("/livez", "/readyz", "/actuator/health")) {
            ResponseEntity<Map> response = restTemplate.getForEntity(url(endpoint), Map.class);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals("UP", response.getBody().get("status"));
            assertFalse(response.getBody().containsKey("components"));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void protectsOwnedLinksAndCreationFromUnauthenticatedAndOtherUserRequests() {
        ResponseEntity<String> anonymousResponse = restTemplate.getForEntity(url("/api/urls"), String.class);
        assertEquals(HttpStatus.UNAUTHORIZED, anonymousResponse.getStatusCode());

        ResponseEntity<Map> anonymousCreateResponse = restTemplate.exchange(
                url("/api/urls"),
                HttpMethod.POST,
                new HttpEntity<>(Map.of("originalUrl", "https://example.com"), new HttpHeaders()),
                Map.class);
        assertEquals(HttpStatus.UNAUTHORIZED, anonymousCreateResponse.getStatusCode());
        assertTrue(anonymousCreateResponse.getBody().containsKey("message"));

        ResponseEntity<Map> invalidTokenResponse = restTemplate.exchange(
                url("/api/urls"),
                HttpMethod.GET,
                authenticated("not-a-valid-token", null),
                Map.class);
        assertEquals(HttpStatus.UNAUTHORIZED, invalidTokenResponse.getStatusCode());
        assertTrue(invalidTokenResponse.getBody().containsKey("message"));

        String ownerToken = registerAndGetToken("owner-" + UUID.randomUUID() + "@example.com");
        String otherToken = registerAndGetToken("other-" + UUID.randomUUID() + "@example.com");
        ResponseEntity<Map> createdLink = restTemplate.exchange(
                url("/api/urls"),
                HttpMethod.POST,
                authenticated(ownerToken, Map.of(
                        "originalUrl", "https://example.com/private",
                        "customAlias", "private-link")),
                Map.class);
        assertEquals(HttpStatus.CREATED, createdLink.getStatusCode());
        Number id = (Number) createdLink.getBody().get("id");

        ResponseEntity<String> otherUserResponse = restTemplate.exchange(
                url("/api/urls/" + id),
                HttpMethod.GET,
                authenticated(otherToken, null),
                String.class);
        assertEquals(HttpStatus.NOT_FOUND, otherUserResponse.getStatusCode());

        ResponseEntity<Map> ownerResponse = restTemplate.exchange(
                url("/api/urls/" + id),
                HttpMethod.GET,
                authenticated(ownerToken, null),
                Map.class);
        assertEquals(HttpStatus.OK, ownerResponse.getStatusCode());
        assertEquals("https://example.com/private", ownerResponse.getBody().get("originalUrl"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void rejectsMalformedAndUnsafeUrlDestinationsWithConsistentErrors() {
        String token = registerAndGetToken("validation-" + UUID.randomUUID() + "@example.com");

        for (String invalidDestination : List.of(
                "ftp://example.com/file",
                "javascript:alert(1)",
                "file:///etc/passwd",
                "https:///missing-host",
                "https://example.com:",
                "https://example.com:65536",
                "https://example.com/%zz",
                "https://user:password@example.com")) {
            ResponseEntity<Map> invalidUrl = restTemplate.exchange(
                    url("/api/urls"),
                    HttpMethod.POST,
                    authenticated(token, Map.of("originalUrl", invalidDestination)),
                    Map.class);
            assertEquals(HttpStatus.BAD_REQUEST, invalidUrl.getStatusCode(), invalidDestination);
            assertEquals("Enter a valid http or https URL.", invalidUrl.getBody().get("message"));
        }

        ResponseEntity<Map> createdLink = restTemplate.exchange(
                url("/api/urls"),
                HttpMethod.POST,
                authenticated(token, Map.of("originalUrl", "https://example.com/file")),
                Map.class);
        assertEquals(HttpStatus.CREATED, createdLink.getStatusCode());
        Number id = (Number) createdLink.getBody().get("id");

        ResponseEntity<Map> missingActive = restTemplate.exchange(
                url("/api/urls/" + id + "/active"),
                HttpMethod.PATCH,
                authenticated(token, Map.of()),
                Map.class);
        assertEquals(HttpStatus.BAD_REQUEST, missingActive.getStatusCode());
        assertTrue(missingActive.getBody().containsKey("message"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void redirectReturnsFoundWithLocationInsteadOfFollowingDestination() throws Exception {
        String token = registerAndGetToken("redirect-" + UUID.randomUUID() + "@example.com");
        ResponseEntity<Map> createdLink = restTemplate.exchange(
                url("/api/urls"),
                HttpMethod.POST,
                authenticated(token, Map.of(
                        "originalUrl", "https://destination.example/landing",
                        "customAlias", "redirect-link")),
                Map.class);
        assertEquals(HttpStatus.CREATED, createdLink.getStatusCode());

        mockMvc.perform(get("/redirect-link"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://destination.example/landing"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void rejectsAliasesOutsideTheDocumentedFormat() {
        String token = registerAndGetToken("alias-validation-" + UUID.randomUUID() + "@example.com");

        ResponseEntity<Map> response = restTemplate.exchange(
                url("/api/urls"),
                HttpMethod.POST,
                authenticated(token, Map.of(
                        "originalUrl", "https://example.com",
                        "customAlias", "not a valid alias")),
                Map.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().containsKey("message"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void validatesAuthenticationRequestsAndReturnsStructuredApiErrors() {
        ResponseEntity<Map> invalidRegistration = restTemplate.postForEntity(
                url("/api/auth/register"),
                Map.of("name", "A", "email", "not-an-email", "password", "short"),
                Map.class);
        assertEquals(HttpStatus.BAD_REQUEST, invalidRegistration.getStatusCode());
        assertTrue(invalidRegistration.getBody().containsKey("message"));

        String email = "login-" + UUID.randomUUID() + "@example.com";
        String password = "correct-horse-42";
        ResponseEntity<Map> registration = restTemplate.postForEntity(
                url("/api/auth/register"),
                Map.of("name", "Integration User", "email", email, "password", password),
                Map.class);
        assertEquals(HttpStatus.CREATED, registration.getStatusCode());

        ResponseEntity<Map> login = restTemplate.postForEntity(
                url("/api/auth/login"),
                Map.of("email", email, "password", password),
                Map.class);
        assertEquals(HttpStatus.OK, login.getStatusCode());
        assertNotNull(login.getBody().get("token"));

        ResponseEntity<Map> badCredentials = restTemplate.postForEntity(
                url("/api/auth/login"),
                Map.of("email", email, "password", "incorrect-password"),
                Map.class);
        assertEquals(HttpStatus.UNAUTHORIZED, badCredentials.getStatusCode());
        assertTrue(badCredentials.getBody().containsKey("message"));

        ResponseEntity<Map> missingShortLink = restTemplate.getForEntity(
                url("/unknown-short-link"),
                Map.class);
        assertEquals(HttpStatus.NOT_FOUND, missingShortLink.getStatusCode());
        assertTrue(missingShortLink.getBody().containsKey("message"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void registersCreatesTracksSearchesDisablesAndRevokesAccess() {
        String email = "user-" + UUID.randomUUID() + "@example.com";
        ResponseEntity<Map> registration = restTemplate.postForEntity(
                url("/api/auth/register"),
                Map.of("name", "Integration User", "email", email, "password", "correct-horse-42"),
                Map.class);

        assertEquals(HttpStatus.CREATED, registration.getStatusCode());
        String token = (String) registration.getBody().get("token");
        assertNotNull(token);

        ResponseEntity<Map> link = restTemplate.exchange(
                url("/api/urls"),
                HttpMethod.POST,
                authenticated(token, Map.of(
                        "originalUrl", "http://localhost:" + port + "/actuator/health",
                        "customAlias", "integration-link")),
                Map.class);
        assertEquals(HttpStatus.CREATED, link.getStatusCode());
        Number id = (Number) link.getBody().get("id");

        ResponseEntity<Map> list = restTemplate.exchange(
                url("/api/urls?search=actuator&status=active&page=0&size=10"),
                HttpMethod.GET,
                authenticated(token, null),
                Map.class);
        assertEquals(HttpStatus.OK, list.getStatusCode());
        assertEquals(1, ((List<?>) list.getBody().get("content")).size());

        ResponseEntity<String> redirect = restTemplate.getForEntity(url("/integration-link"), String.class);
        assertEquals(HttpStatus.OK, redirect.getStatusCode());
        assertTrue(redirect.getBody().contains("UP"));

        ResponseEntity<Map> history = restTemplate.exchange(
                url("/api/urls/" + id + "/clicks?page=0&size=10"),
                HttpMethod.GET,
                authenticated(token, null),
                Map.class);
        assertEquals(1, ((List<?>) history.getBody().get("content")).size());

        ResponseEntity<Map> analytics = restTemplate.exchange(
                url("/api/analytics/summary"),
                HttpMethod.GET,
                authenticated(token, null),
                Map.class);
        assertEquals(HttpStatus.OK, analytics.getStatusCode());
        assertEquals(1, analytics.getBody().get("totalClicks"));
        assertEquals(1, analytics.getBody().get("weekClicks"));
        assertEquals(1, ((List<?>) analytics.getBody().get("dailyClicks")).size());

        ResponseEntity<Map> disabled = restTemplate.exchange(
                url("/api/urls/" + id + "/active"),
                HttpMethod.PATCH,
                authenticated(token, Map.of("active", false)),
                Map.class);
        assertEquals(HttpStatus.OK, disabled.getStatusCode());
        assertEquals(false, disabled.getBody().get("active"));

        ResponseEntity<Void> logout = restTemplate.exchange(
                url("/api/auth/logout"),
                HttpMethod.POST,
                authenticated(token, null),
                Void.class);
        assertEquals(HttpStatus.NO_CONTENT, logout.getStatusCode());

        ResponseEntity<String> afterLogout = restTemplate.exchange(
                url("/api/urls"),
                HttpMethod.GET,
                authenticated(token, null),
                String.class);
        assertEquals(HttpStatus.UNAUTHORIZED, afterLogout.getStatusCode());
    }

    private HttpEntity<?> authenticated(String token, Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return new HttpEntity<>(body, headers);
    }

    private String registerAndGetToken(String email) {
        ResponseEntity<Map> registration = restTemplate.postForEntity(
                url("/api/auth/register"),
                Map.of("name", "Integration User", "email", email, "password", "correct-horse-42"),
                Map.class);
        assertEquals(HttpStatus.CREATED, registration.getStatusCode());
        return (String) registration.getBody().get("token");
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }
}
