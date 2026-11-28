package com.apexcare.patient.controller;

import com.apexcare.patient.dto.PatientCreateRequest;
import com.apexcare.patient.entity.Patient;
import com.apexcare.patient.security.JwtAuthenticationFilter;
import com.apexcare.patient.security.JwtUtil;
import com.apexcare.patient.security.SecurityConfig;
import com.apexcare.patient.service.PatientService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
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

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PatientController.class)
@Import({SecurityConfig.class, JwtUtil.class, JwtAuthenticationFilter.class})
@ActiveProfiles("test")
class PatientControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @MockBean
    private PatientService patientService;

    private String adminToken;
    private String receptionistToken;
    private String doctorToken;

    @BeforeEach
    void setUp() {
        adminToken = jwtUtil.generateToken("adminUser", "ADMIN");
        receptionistToken = jwtUtil.generateToken("recUser", "RECEPTIONIST");
        doctorToken = jwtUtil.generateToken("docUser", "DOCTOR");
    }

    @Test
    @DisplayName("Without JWT token returns 401 Unauthorized")
    void testMissingTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/patients/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("RECEPTIONIST deleting a patient returns 403 Forbidden (requires ADMIN)")
    void testReceptionistDeletingPatientReturns403() throws Exception {
        mockMvc.perform(delete("/api/patients/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + receptionistToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Validation error on creating patient returns 400 Bad Request")
    void testCreatePatientValidationErrorReturns400() throws Exception {
        PatientCreateRequest invalid = PatientCreateRequest.builder()
                .firstName("") // Blank
                .lastName("") // Blank
                .phone("") // Blank
                .gender("") // Blank
                .build();

        mockMvc.perform(post("/api/patients")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + receptionistToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details").isArray());
    }

    @Test
    @DisplayName("RECEPTIONIST successfully creating patient returns 201 Created")
    void testCreatePatientSuccessReturns201() throws Exception {
        PatientCreateRequest request = PatientCreateRequest.builder()
                .firstName("Alice")
                .lastName("Smith")
                .gender("Female")
                .dateOfBirth(LocalDate.of(1995, 3, 10))
                .phone("9988776655")
                .email("alice@example.com")
                .build();

        Patient saved = Patient.builder()
                .id(1L)
                .patientCode("PAT-0001")
                .firstName("Alice")
                .lastName("Smith")
                .phone("9988776655")
                .build();

        when(patientService.createPatient(any(PatientCreateRequest.class))).thenReturn(saved);

        mockMvc.perform(post("/api/patients")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + receptionistToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.patientCode").value("PAT-0001"));
    }

    @Test
    @DisplayName("ADMIN successfully deleting patient returns 200 OK")
    void testAdminDeletingPatientSuccess() throws Exception {
        doNothing().when(patientService).deletePatient(1L);

        mockMvc.perform(delete("/api/patients/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}
