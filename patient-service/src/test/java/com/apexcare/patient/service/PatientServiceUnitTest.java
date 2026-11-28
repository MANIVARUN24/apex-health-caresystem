package com.apexcare.patient.service;

import com.apexcare.patient.dto.PatientCreateRequest;
import com.apexcare.patient.entity.Patient;
import com.apexcare.patient.exception.DuplicateResourceException;
import com.apexcare.patient.exception.ResourceNotFoundException;
import com.apexcare.patient.repository.PatientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PatientServiceUnitTest {

    @Mock
    private PatientRepository patientRepository;

    @InjectMocks
    private PatientService patientService;

    private PatientCreateRequest createRequest;

    @BeforeEach
    void setUp() {
        createRequest = PatientCreateRequest.builder()
                .firstName("John")
                .lastName("Doe")
                .dateOfBirth(LocalDate.of(1990, 5, 15))
                .gender("Male")
                .phone("9876543210")
                .email("john.doe@example.com")
                .address("123 Health Ave")
                .bloodGroup("O+")
                .allergies("Penicillin")
                .medicalHistory("None")
                .build();
    }

    @Test
    @DisplayName("Create patient successfully")
    void testCreatePatientSuccess() {
        when(patientRepository.existsByPhone("9876543210")).thenReturn(false);
        when(patientRepository.findTopByOrderByIdDesc()).thenReturn(Optional.empty());

        Patient savedPatient = Patient.builder()
                .id(1L)
                .patientCode("PAT-0001")
                .firstName("John")
                .lastName("Doe")
                .dateOfBirth(LocalDate.of(1990, 5, 15))
                .gender("Male")
                .phone("9876543210")
                .email("john.doe@example.com")
                .address("123 Health Ave")
                .bloodGroup("O+")
                .allergies("Penicillin")
                .medicalHistory("None")
                .build();

        when(patientRepository.save(any(Patient.class))).thenReturn(savedPatient);

        Patient result = patientService.createPatient(createRequest);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("PAT-0001", result.getPatientCode());
        assertEquals("John", result.getFirstName());
        verify(patientRepository, times(1)).save(any(Patient.class));
    }

    @Test
    @DisplayName("Create patient with duplicate phone throws DuplicateResourceException")
    void testCreatePatientDuplicatePhone() {
        when(patientRepository.existsByPhone("9876543210")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> patientService.createPatient(createRequest));
        verify(patientRepository, never()).save(any(Patient.class));
    }

    @Test
    @DisplayName("Get patient by non-existent id throws ResourceNotFoundException")
    void testGetPatientNotFound() {
        when(patientRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> patientService.getPatientById(999L));
        verify(patientRepository, times(1)).findById(999L);
    }

    @Test
    @DisplayName("Update patient successfully")
    void testUpdatePatientSuccess() {
        Patient existing = Patient.builder().id(1L).patientCode("PAT-0001").phone("9876543210").firstName("Old").lastName("Name").build();
        when(patientRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(patientRepository.existsByPhoneAndIdNot("9876543211", 1L)).thenReturn(false);
        when(patientRepository.save(any(Patient.class))).thenAnswer(i -> i.getArgument(0));

        com.apexcare.patient.dto.PatientUpdateRequest updateReq = com.apexcare.patient.dto.PatientUpdateRequest.builder()
                .firstName("New")
                .lastName("Name")
                .dateOfBirth(LocalDate.of(1990, 1, 1))
                .gender("Male")
                .phone("9876543211")
                .build();

        Patient updated = patientService.updatePatient(1L, updateReq);
        assertEquals("New", updated.getFirstName());
        assertEquals("9876543211", updated.getPhone());
    }

    @Test
    @DisplayName("Delete patient successfully")
    void testDeletePatientSuccess() {
        Patient existing = Patient.builder().id(1L).patientCode("PAT-0001").build();
        when(patientRepository.findById(1L)).thenReturn(Optional.of(existing));

        patientService.deletePatient(1L);
        verify(patientRepository).delete(existing);
    }

    @Test
    @DisplayName("Check patient existsById returns true")
    void testExistsById() {
        when(patientRepository.existsById(1L)).thenReturn(true);
        assertTrue(patientService.existsById(1L));
    }

    @Test
    @DisplayName("Search patients calls repository with trimmed query")
    void testSearchPatients() {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(0, 10);
        org.springframework.data.domain.Page<Patient> mockPage = new org.springframework.data.domain.PageImpl<>(java.util.List.of());
        when(patientRepository.searchPatients("John", pageable)).thenReturn(mockPage);

        org.springframework.data.domain.Page<Patient> result = patientService.searchPatients("  John  ", pageable);
        assertNotNull(result);
        verify(patientRepository).searchPatients("John", pageable);
    }

    @Test
    @DisplayName("Update patient with duplicate phone throws DuplicateResourceException")
    void testUpdatePatientDuplicatePhone() {
        Patient existing = Patient.builder().id(1L).patientCode("PAT-0001").phone("9876543210").build();
        when(patientRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(patientRepository.existsByPhoneAndIdNot("9999999999", 1L)).thenReturn(true);

        com.apexcare.patient.dto.PatientUpdateRequest updateReq = com.apexcare.patient.dto.PatientUpdateRequest.builder()
                .firstName("New")
                .lastName("Name")
                .dateOfBirth(LocalDate.of(1990, 1, 1))
                .gender("Male")
                .phone("9999999999")
                .build();

        assertThrows(DuplicateResourceException.class, () -> patientService.updatePatient(1L, updateReq));
        verify(patientRepository, never()).save(any(Patient.class));
    }

    @Test
    @DisplayName("Patch medical history updates allergies and medical history")
    void testPatchMedicalHistory() {
        Patient existing = Patient.builder().id(1L).patientCode("PAT-0001").allergies("None").medicalHistory("None").build();
        when(patientRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(patientRepository.save(any(Patient.class))).thenAnswer(i -> i.getArgument(0));

        com.apexcare.patient.dto.MedicalHistoryUpdateRequest req = new com.apexcare.patient.dto.MedicalHistoryUpdateRequest("Sulfa", "Asthma");
        Patient patched = patientService.patchMedicalHistory(1L, req);

        assertEquals("Sulfa", patched.getAllergies());
        assertEquals("Asthma", patched.getMedicalHistory());
    }
}
