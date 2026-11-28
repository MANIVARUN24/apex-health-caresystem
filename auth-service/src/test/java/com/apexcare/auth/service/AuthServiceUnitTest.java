package com.apexcare.auth.service;

import com.apexcare.auth.dto.AuthResponse;
import com.apexcare.auth.dto.LoginRequest;
import com.apexcare.auth.dto.RegisterRequest;
import com.apexcare.auth.dto.ValidateResponse;
import com.apexcare.auth.entity.Role;
import com.apexcare.auth.entity.User;
import com.apexcare.auth.exception.DuplicateResourceException;
import com.apexcare.auth.repository.UserRepository;
import com.apexcare.auth.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceUnitTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private AuthenticationManager authenticationManager;

    @InjectMocks
    private AuthService authService;

    private User sampleUser;

    @BeforeEach
    void setUp() {
        sampleUser = User.builder()
                .id(1L)
                .username("doctor1")
                .email("doctor1@apexcare.test")
                .password("encoded_pass")
                .role(Role.DOCTOR)
                .enabled(true)
                .build();
    }

    @Test
    @DisplayName("Register user successfully with hashed password")
    void testRegisterSuccess() {
        RegisterRequest request = RegisterRequest.builder()
                .username("doctor1")
                .email("doctor1@apexcare.test")
                .password("plain_pass")
                .role(Role.DOCTOR)
                .build();

        when(userRepository.existsByUsername("doctor1")).thenReturn(false);
        when(userRepository.existsByEmail("doctor1@apexcare.test")).thenReturn(false);
        when(passwordEncoder.encode("plain_pass")).thenReturn("encoded_pass");
        when(userRepository.save(any(User.class))).thenReturn(sampleUser);

        User created = authService.register(request);

        assertNotNull(created);
        assertEquals("doctor1", created.getUsername());
        verify(passwordEncoder).encode("plain_pass");
        verify(userRepository).save(any(User.class));
    }

    @Test
    @DisplayName("Register duplicate username throws DuplicateResourceException")
    void testRegisterDuplicateUsername() {
        RegisterRequest request = RegisterRequest.builder()
                .username("doctor1")
                .password("plain_pass")
                .build();

        when(userRepository.existsByUsername("doctor1")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> authService.register(request));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Register duplicate email throws DuplicateResourceException")
    void testRegisterDuplicateEmail() {
        RegisterRequest request = RegisterRequest.builder()
                .username("newUser")
                .email("doctor1@apexcare.test")
                .password("plain_pass")
                .build();

        when(userRepository.existsByUsername("newUser")).thenReturn(false);
        when(userRepository.existsByEmail("doctor1@apexcare.test")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> authService.register(request));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Login with valid credentials returns token and role claims")
    void testLoginSuccess() {
        LoginRequest request = new LoginRequest("doctor1", "plain_pass");

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(new UsernamePasswordAuthenticationToken("doctor1", "plain_pass"));
        when(userRepository.findByUsername("doctor1")).thenReturn(Optional.of(sampleUser));
        when(jwtUtil.generateToken("doctor1", "DOCTOR")).thenReturn("valid.jwt.token");
        when(jwtUtil.getExpirationMs()).thenReturn(3600000L);

        AuthResponse response = authService.login(request);

        assertNotNull(response);
        assertEquals("valid.jwt.token", response.getToken());
        assertEquals("DOCTOR", response.getRole());
        assertEquals("doctor1", response.getUsername());
        assertEquals(3600L, response.getExpiresIn());
    }

    @Test
    @DisplayName("Login with invalid username throws BadCredentialsException")
    void testLoginUserNotFound() {
        LoginRequest request = new LoginRequest("unknown", "pass");

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(new UsernamePasswordAuthenticationToken("unknown", "pass"));
        when(userRepository.findByUsername("unknown")).thenReturn(Optional.empty());

        assertThrows(BadCredentialsException.class, () -> authService.login(request));
    }

    @Test
    @DisplayName("Validate header with valid token returns true and claims")
    void testValidateSuccess() {
        String authHeader = "Bearer valid.token";

        when(jwtUtil.validateToken("valid.token")).thenReturn(true);
        when(jwtUtil.extractUsername("valid.token")).thenReturn("admin");
        when(jwtUtil.extractRole("valid.token")).thenReturn("ADMIN");

        ValidateResponse response = authService.validate(authHeader);

        assertTrue(response.isValid());
        assertEquals("admin", response.getUsername());
        assertEquals("ADMIN", response.getRole());
    }

    @Test
    @DisplayName("Validate null or blank header returns invalid response")
    void testValidateBlankHeader() {
        ValidateResponse resNull = authService.validate(null);
        assertFalse(resNull.isValid());

        ValidateResponse resBlank = authService.validate("   ");
        assertFalse(resBlank.isValid());
    }

    @Test
    @DisplayName("Validate invalid or expired token returns invalid response")
    void testValidateInvalidToken() {
        when(jwtUtil.validateToken("invalid.token")).thenReturn(false);

        ValidateResponse response = authService.validate("Bearer invalid.token");
        assertFalse(response.isValid());
    }

    @Test
    @DisplayName("getAllUsers returns full list of users")
    void testGetAllUsers() {
        when(userRepository.findAll()).thenReturn(List.of(sampleUser));

        List<User> list = authService.getAllUsers();
        assertEquals(1, list.size());
        assertEquals("doctor1", list.get(0).getUsername());
    }
}
