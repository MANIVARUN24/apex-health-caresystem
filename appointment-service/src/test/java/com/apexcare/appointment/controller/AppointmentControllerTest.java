package com.apexcare.appointment.controller;

import com.apexcare.appointment.dto.BookAppointmentRequest;
import com.apexcare.appointment.dto.DoctorDTO;
import com.apexcare.appointment.entity.Appointment;
import com.apexcare.appointment.entity.AppointmentStatus;
import com.apexcare.appointment.entity.Doctor;
import com.apexcare.appointment.security.JwtAuthenticationFilter;
import com.apexcare.appointment.security.JwtUtil;
import com.apexcare.appointment.security.SecurityConfig;
import com.apexcare.appointment.service.AppointmentService;
import com.apexcare.appointment.service.DoctorService;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({AppointmentController.class, DoctorController.class})
@Import({SecurityConfig.class, JwtUtil.class, JwtAuthenticationFilter.class})
@ActiveProfiles("test")
class AppointmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @MockBean
    private AppointmentService appointmentService;

    @MockBean
    private DoctorService doctorService;

    private String adminToken;
    private String doctorToken;
    private String billingStaffToken;
    private String receptionistToken;

    @BeforeEach
    void setUp() {
        adminToken = jwtUtil.generateToken("adminUser", "ADMIN");
        doctorToken = jwtUtil.generateToken("docUser", "DOCTOR");
        billingStaffToken = jwtUtil.generateToken("billUser", "BILLING_STAFF");
        receptionistToken = jwtUtil.generateToken("recUser", "RECEPTIONIST");
    }

    @Test
    @DisplayName("Without JWT token returns 401 Unauthorized")
    void testMissingTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/appointments/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("BILLING_STAFF booking appointment returns 403 Forbidden")
    void testBillingStaffBookingReturns403() throws Exception {
        BookAppointmentRequest request = BookAppointmentRequest.builder()
                .patientId(1L)
                .doctorId(1L)
                .appointmentDate(LocalDate.now().plusDays(2))
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(10, 30))
                .reason("General Checkup")
                .build();

        mockMvc.perform(post("/api/appointments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + billingStaffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("DOCTOR creating doctor returns 403 Forbidden (requires ADMIN)")
    void testDoctorCreatingDoctorReturns403() throws Exception {
        DoctorDTO doctorDTO = DoctorDTO.builder()
                .name("Dr. House")
                .specialization("Diagnostics")
                .consultationFee(BigDecimal.valueOf(1000.00))
                .active(true)
                .build();

        mockMvc.perform(post("/api/doctors")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(doctorDTO)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Validation error on booking returns 400 Bad Request")
    void testBookingValidationErrorReturns400() throws Exception {
        BookAppointmentRequest invalid = BookAppointmentRequest.builder()
                .patientId(null) // invalid null
                .doctorId(null)
                .build();

        mockMvc.perform(post("/api/appointments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + receptionistToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("RECEPTIONIST booking appointment returns 201 Created")
    void testReceptionistBookingSuccessReturns201() throws Exception {
        BookAppointmentRequest request = BookAppointmentRequest.builder()
                .patientId(1L)
                .doctorId(1L)
                .appointmentDate(LocalDate.now().plusDays(2))
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(10, 30))
                .reason("General Checkup")
                .build();

        Appointment saved = Appointment.builder()
                .id(100L)
                .patientId(1L)
                .doctorId(1L)
                .appointmentDate(LocalDate.now().plusDays(2))
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(10, 30))
                .status(AppointmentStatus.SCHEDULED)
                .build();

        when(appointmentService.bookAppointment(any(BookAppointmentRequest.class))).thenReturn(saved);

        mockMvc.perform(post("/api/appointments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + receptionistToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(100));
    }
}
