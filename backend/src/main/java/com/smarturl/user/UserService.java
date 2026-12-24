package com.smarturl.user;

import com.smarturl.user.UserDtos.PasswordUpdateRequest;
import com.smarturl.user.UserDtos.ProfileUpdateRequest;
import com.smarturl.user.UserDtos.UserResponse;
import jakarta.persistence.EntityNotFoundException;
import java.nio.charset.StandardCharsets;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public UserResponse getProfile(String email) {
        return UserResponse.from(findUser(email));
    }

    @Transactional
    public UserResponse updateProfile(String email, ProfileUpdateRequest request) {
        UserEntity user = findUser(email);
        user.setName(request.name().trim());
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public void updatePassword(String email, PasswordUpdateRequest request) {
        UserEntity user = findUser(email);
        if (request.currentPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }
        if (request.newPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must not exceed 72 UTF-8 bytes.");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.invalidateTokens();
        userRepository.save(user);
    }

    private UserEntity findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new EntityNotFoundException("Account not found."));
    }
}
