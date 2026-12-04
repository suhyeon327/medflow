package com.medflow.doctor.service;

import com.medflow.common.exception.BusinessException;
import com.medflow.common.exception.ErrorCode;
import com.medflow.doctor.dto.request.DoctorUpdateRequest;
import com.medflow.doctor.dto.response.AdminDoctorApproveResponse;
import com.medflow.doctor.dto.response.AdminDoctorDetailResponse;
import com.medflow.doctor.dto.response.AdminDoctorListResponse;
import com.medflow.doctor.dto.response.AdminDoctorPageResponse;
import com.medflow.doctor.dto.response.AdminDoctorRejectResponse;
import com.medflow.doctor.entity.Doctor;
import com.medflow.doctor.entity.DoctorStatus;
import com.medflow.doctor.repository.DoctorRepository;
import com.medflow.hospital.entity.Hospital;
import com.medflow.hospital.repository.HospitalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class AdminDoctorService {

    private final DoctorRepository doctorRepository;
    private final HospitalRepository hospitalRepository;

    // 의사 상세 조회
    @Transactional(readOnly = true)
    public AdminDoctorDetailResponse getDoctorDetail(Long doctorId) {
        return AdminDoctorDetailResponse.from(getDoctor(doctorId));
    }

    // 의사 승인 대기 목록 조회
    @Transactional(readOnly = true)
    public AdminDoctorPageResponse getDoctors(DoctorStatus status, Pageable pageable) {

        Page<Doctor> doctors = status == null
                ? doctorRepository.findAll(pageable)
                : doctorRepository.findAllByStatus(status, pageable);

        return AdminDoctorPageResponse.from(doctors.map(AdminDoctorListResponse::from));
    }

    // 의사 정보 수정
    public AdminDoctorDetailResponse updateDoctor(Long doctorId, DoctorUpdateRequest request) {
        Doctor doctor = getDoctor(doctorId);

        Hospital hospital = hospitalRepository.findById(request.getHospitalId())
                .orElseThrow(() -> new BusinessException(ErrorCode.HOSPITAL_NOT_FOUND));

        if (!doctor.getLicenseNumber().equals(request.getLicenseNumber())
                && doctorRepository.existsByLicenseNumber(request.getLicenseNumber())) {
            throw new BusinessException(ErrorCode.LICENSE_NUMBER_ALREADY_EXISTS);
        }

        doctor.updateByAdmin(
                hospital,
                request.getName(),
                request.getLicenseNumber(),
                request.getSpecialty()
        );

        return AdminDoctorDetailResponse.from(doctor);
    }

    // 의사 승인
    public AdminDoctorApproveResponse approveDoctor(Long doctorId) {
        Doctor doctor = getDoctor(doctorId);
        doctor.approve();
        return AdminDoctorApproveResponse.from(doctor);
    }

    // 의사 반려
    public AdminDoctorRejectResponse rejectDoctor(Long doctorId) {
        Doctor doctor = getDoctor(doctorId);
        doctor.reject();
        return AdminDoctorRejectResponse.from(doctor);
    }

    private Doctor getDoctor(Long doctorId) {
        return doctorRepository.findById(doctorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.DOCTOR_NOT_FOUND));
    }
}
