package com.apexcare.auth.service;

import com.apexcare.auth.dto.*;
import com.apexcare.auth.entity.User;
import com.apexcare.auth.exception.ResourceNotFoundException;
import com.apexcare.auth.repository.UserRepository;
import com.apexcare.auth.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final AuthenticationManager authenticationManager;

    @Transactional
    public User register(RegisterRequest request) {
        String trimmedUsername = request.getUsername().trim();
        if (userRepository.existsByUsername(trimmedUsername)) {
            throw new com.apexcare.auth.exception.DuplicateResourceException("Username is already taken: " + trimmedUsername);
        }

        if (request.getEmail() != null && !request.getEmail().isBlank()) {
            String trimmedEmail = request.getEmail().trim();
            if (userRepository.existsByEmail(trimmedEmail)) {
                throw new com.apexcare.auth.exception.DuplicateResourceException("Email is already registered: " + trimmedEmail);
            }
        }

        com.apexcare.auth.entity.Role assignedRole = request.getRole() != null ? request.getRole() : com.apexcare.auth.entity.Role.USER;

        User user = User.builder()
                .username(trimmedUsername)
                .email(request.getEmail() != null && !request.getEmail().isBlank() ? request.getEmail().trim() : null)
                .password(passwordEncoder.encode(request.getPassword()))
                .role(assignedRole)
                .enabled(true)
                .build();

        return userRepository.save(user);
    }

    public AuthResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername().trim(), request.getPassword())
        );

        User user = userRepository.findByUsername(request.getUsername().trim())
                .orElseThrow(() -> new BadCredentialsException("Invalid username or password"));

        String token = jwtUtil.generateToken(user.getUsername(), user.getRole().name());

        return AuthResponse.builder()
                .token(token)
                .expiresIn(jwtUtil.getExpirationMs() / 1000)
                .role(user.getRole().name())
                .username(user.getUsername())
                .build();
    }

    public ValidateResponse validate(String authHeader) {
        if (authHeader == null || authHeader.isBlank()) {
            return ValidateResponse.builder()
                    .valid(false)
                    .username(null)
                    .role(null)
                    .build();
        }

        String token = authHeader.startsWith("Bearer ") ? authHeader.substring(7).trim() : authHeader.trim();

        if (!jwtUtil.validateToken(token)) {
            return ValidateResponse.builder()
                    .valid(false)
                    .username(null)
                    .role(null)
                    .build();
        }

        String username = jwtUtil.extractUsername(token);
        String role = jwtUtil.extractRole(token);

        return ValidateResponse.builder()
                .valid(true)
                .username(username)
                .role(role)
                .build();
    }

    public java.util.List<User> getAllUsers() {
        return userRepository.findAll();
    }
}
