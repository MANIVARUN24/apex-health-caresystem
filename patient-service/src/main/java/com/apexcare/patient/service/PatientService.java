package com.apexcare.patient.service;

import com.apexcare.patient.dto.MedicalHistoryUpdateRequest;
import com.apexcare.patient.dto.PatientCreateRequest;
import com.apexcare.patient.dto.PatientUpdateRequest;
import com.apexcare.patient.entity.Patient;
import com.apexcare.patient.exception.DuplicateResourceException;
import com.apexcare.patient.exception.ResourceNotFoundException;
import com.apexcare.patient.repository.PatientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PatientService {

    private final PatientRepository patientRepository;

    @Transactional
    public Patient createPatient(PatientCreateRequest request) {
        if (patientRepository.existsByPhone(request.getPhone().trim())) {
            throw new DuplicateResourceException("Patient already registered with phone: " + request.getPhone());
        }

        String patientCode = generatePatientCode();

        Patient patient = Patient.builder()
                .patientCode(patientCode)
                .firstName(request.getFirstName().trim())
                .lastName(request.getLastName().trim())
                .dateOfBirth(request.getDateOfBirth())
                .gender(request.getGender().trim())
                .phone(request.getPhone().trim())
                .email(request.getEmail() != null ? request.getEmail().trim() : null)
                .address(request.getAddress())
                .bloodGroup(request.getBloodGroup())
                .allergies(request.getAllergies())
                .medicalHistory(request.getMedicalHistory())
                .build();

        return patientRepository.save(patient);
    }

    @Transactional(readOnly = true)
    public Patient getPatientById(Long id) {
        return patientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found with id: " + id));
    }

    @Transactional(readOnly = true)
    public Page<Patient> searchPatients(String search, Pageable pageable) {
        return patientRepository.searchPatients(search != null ? search.trim() : null, pageable);
    }

    @Transactional
    public Patient updatePatient(Long id, PatientUpdateRequest request) {
        Patient patient = getPatientById(id);

        if (patientRepository.existsByPhoneAndIdNot(request.getPhone().trim(), id)) {
            throw new DuplicateResourceException("Another patient already exists with phone: " + request.getPhone());
        }

        patient.setFirstName(request.getFirstName().trim());
        patient.setLastName(request.getLastName().trim());
        patient.setDateOfBirth(request.getDateOfBirth());
        patient.setGender(request.getGender().trim());
        patient.setPhone(request.getPhone().trim());
        patient.setEmail(request.getEmail() != null ? request.getEmail().trim() : null);
        patient.setAddress(request.getAddress());
        patient.setBloodGroup(request.getBloodGroup());
        patient.setAllergies(request.getAllergies());
        patient.setMedicalHistory(request.getMedicalHistory());

        return patientRepository.save(patient);
    }

    @Transactional
    public void deletePatient(Long id) {
        Patient patient = getPatientById(id);
        patientRepository.delete(patient);
    }

    @Transactional(readOnly = true)
    public boolean existsById(Long id) {
        return patientRepository.existsById(id);
    }

    @Transactional
    public Patient patchMedicalHistory(Long id, MedicalHistoryUpdateRequest request) {
        Patient patient = getPatientById(id);
        if (request.getAllergies() != null) {
            patient.setAllergies(request.getAllergies());
        }
        if (request.getMedicalHistory() != null) {
            patient.setMedicalHistory(request.getMedicalHistory());
        }
        return patientRepository.save(patient);
    }

    private synchronized String generatePatientCode() {
        return patientRepository.findTopByOrderByIdDesc()
                .map(p -> String.format("PAT-%04d", p.getId() + 1))
                .orElse("PAT-0001");
    }
}
