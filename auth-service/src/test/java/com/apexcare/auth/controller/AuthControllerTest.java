package com.apexcare.auth.controller;

import com.apexcare.auth.dto.ApiResponse;
import com.apexcare.auth.dto.AuthResponse;
import com.apexcare.auth.dto.LoginRequest;
import com.apexcare.auth.dto.RegisterRequest;
import com.apexcare.auth.dto.ValidateResponse;
import com.apexcare.auth.entity.Role;
import com.apexcare.auth.entity.User;
import com.apexcare.auth.security.JwtUtil;
import com.apexcare.auth.security.SecurityConfig;
import com.apexcare.auth.service.AuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, JwtUtil.class, com.apexcare.auth.security.JwtAuthenticationFilter.class})
@ActiveProfiles("test")
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @MockBean
    private AuthService authService;

    @MockBean
    private com.apexcare.auth.repository.UserRepository userRepository;

    @Test
    @DisplayName("Register with validation error (blank username/password) returns 400")
    void testRegisterValidationError() throws Exception {
        RegisterRequest invalidRequest = new RegisterRequest();
        invalidRequest.setUsername(""); // Blank
        invalidRequest.setPassword(""); // Blank
        invalidRequest.setRole(Role.DOCTOR);

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details").isArray());
    }

    @Test
    @DisplayName("Register valid user returns 201 Created")
    void testRegisterSuccess() throws Exception {
        RegisterRequest validRequest = new RegisterRequest();
        validRequest.setUsername("doctor1");
        validRequest.setPassword("Secret@123");
        validRequest.setRole(Role.DOCTOR);

        User savedUser = User.builder()
                .id(1L)
                .username("doctor1")
                .role(Role.DOCTOR)
                .enabled(true)
                .build();

        when(authService.register(any(RegisterRequest.class))).thenReturn(savedUser);

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.username").value("doctor1"))
                .andExpect(jsonPath("$.data.role").value("DOCTOR"));
    }

    @Test
    @DisplayName("Login with valid credentials returns 200 OK with JWT token")
    void testLoginSuccess() throws Exception {
        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setUsername("doctor1");
        loginRequest.setPassword("Secret@123");

        AuthResponse authResponse = AuthResponse.builder()
                .token("mocked.jwt.token")
                .role("DOCTOR")
                .username("doctor1")
                .expiresIn(3600L)
                .build();

        when(authService.login(any(LoginRequest.class))).thenReturn(authResponse);

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("mocked.jwt.token"))
                .andExpect(jsonPath("$.role").value("DOCTOR"))
                .andExpect(jsonPath("$.username").value("doctor1"));
    }

    @Test
    @DisplayName("Validate token returns 200 OK for valid token")
    void testValidateTokenSuccess() throws Exception {
        String token = jwtUtil.generateToken("admin1", "ADMIN");

        ValidateResponse validateResponse = ValidateResponse.builder()
                .valid(true)
                .username("admin1")
                .role("ADMIN")
                .build();

        when(authService.validate("Bearer " + token)).thenReturn(validateResponse);

        mockMvc.perform(get("/auth/validate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.username").value("admin1"))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    @DisplayName("Registering duplicate username or email returns 409 Conflict")
    void testRegisterDuplicateReturns409() throws Exception {
        RegisterRequest request = RegisterRequest.builder()
                .username("existingUser")
                .email("existing@apexcare.test")
                .password("Secret@123")
                .role(Role.USER)
                .build();

        when(authService.register(any(RegisterRequest.class)))
                .thenThrow(new com.apexcare.auth.exception.DuplicateResourceException("Username is already taken: existingUser"));

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"));
    }

    @Test
    @DisplayName("Accessing protected /auth/users without token returns 401 Unauthorized")
    void testGetUsersWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/auth/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("USER accessing ADMIN-only /auth/users returns 403 Forbidden")
    void testUserAccessingAdminOnlyReturns403() throws Exception {
        String userToken = jwtUtil.generateToken("regularUser", "USER");

        mockMvc.perform(get("/auth/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    @DisplayName("ADMIN accessing ADMIN-only /auth/users returns 200 OK")
    void testAdminAccessingAdminOnlyReturns200() throws Exception {
        String adminToken = jwtUtil.generateToken("adminUser", "ADMIN");
        when(authService.getAllUsers()).thenReturn(java.util.Collections.emptyList());

        mockMvc.perform(get("/auth/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray());
    }
}
