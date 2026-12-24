package com.smarturl.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.smarturl.security.JwtService;
import com.smarturl.user.UserDtos.RegisterRequest;
import com.smarturl.user.UserEntity;
import com.smarturl.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private JwtService jwtService;

    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(userRepository, passwordEncoder, authenticationManager, jwtService);
    }

    @Test
    void registrationNormalizesEmailAndStoresOnlyTheEncodedPassword() {
        when(userRepository.existsByEmail("person@example.com")).thenReturn(false);
        when(passwordEncoder.encode("strong-password")).thenReturn("$2a$12$encoded");
        when(userRepository.save(any(UserEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.createToken("person@example.com", 0)).thenReturn("signed-token");

        var response = service.register(new RegisterRequest("Person", " PERSON@EXAMPLE.COM ", "strong-password"));

        ArgumentCaptor<UserEntity> savedUser = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).save(savedUser.capture());
        assertEquals("person@example.com", savedUser.getValue().getEmail());
        assertEquals("$2a$12$encoded", savedUser.getValue().getPasswordHash());
        assertEquals("signed-token", response.token());
    }

    @Test
    void registrationRejectsAnExistingEmail() {
        when(userRepository.existsByEmail("person@example.com")).thenReturn(true);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.register(new RegisterRequest("Person", "person@example.com", "strong-password")));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
    }

    @Test
    void registrationRejectsPasswordsThatExceedBcryptUtf8Limit() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.register(new RegisterRequest("Person", "person@example.com", "😀".repeat(19))));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void logoutInvalidatesPreviouslyIssuedTokens() {
        UserEntity user = new UserEntity("Person", "person@example.com", "$2a$12$encoded");
        when(userRepository.findByEmail(user.getEmail())).thenReturn(java.util.Optional.of(user));

        service.logout(user.getEmail());

        assertEquals(1, user.getTokenVersion());
        verify(userRepository).save(user);
    }
}
