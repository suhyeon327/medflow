package com.medflow.user.service;

import com.medflow.auth.token.service.RefreshTokenService;
import com.medflow.common.exception.BusinessException;
import com.medflow.common.exception.ErrorCode;
import com.medflow.doctor.entity.Doctor;
import com.medflow.doctor.repository.DoctorRepository;
import com.medflow.hospital.entity.Hospital;
import com.medflow.hospital.repository.HospitalRepository;
import com.medflow.patient.entity.Patient;
import com.medflow.patient.repository.PatientRepository;
import com.medflow.user.dto.request.DoctorSignupRequest;
import com.medflow.user.dto.request.PatientSignupRequest;
import com.medflow.user.dto.request.SignupRequest;
import com.medflow.user.dto.request.WithdrawRequest;
import com.medflow.user.dto.response.SignupResponse;
import com.medflow.user.dto.response.WithdrawResponse;
import com.medflow.user.entity.User;
import com.medflow.user.entity.UserRole;
import com.medflow.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final HospitalRepository hospitalRepository;
    private final RefreshTokenService refreshTokenService;
    private final Clock clock;

    // 회원가입
    public SignupResponse signup(SignupRequest request) {

        // PATIENT, DOCTOR만 회원가입 허용
        if (request.role() != UserRole.PATIENT && request.role() != UserRole.DOCTOR) {
            throw new BusinessException(ErrorCode.INVALID_SIGNUP_ROLE);
        }

        // 역할과 전달된 프로필 정보 일치 여부 확인
        validateSignupProfile(request);

        // 이메일 중복 여부
        if (userRepository.existsByEmail(request.email())) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }

        // 의사 회원가입
        Hospital hospital = null;
        if (request.role() == UserRole.DOCTOR) {

            // 의사 요청 정보 꺼내기
            DoctorSignupRequest doctorRequest = request.doctor();

            // 병원 조회
            hospital = hospitalRepository.findById(doctorRequest.hospitalId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.HOSPITAL_NOT_FOUND));

            // 면허번호 중복 검사
            if (doctorRepository.existsByLicenseNumber(doctorRequest.licenseNumber())) {
                throw new BusinessException(ErrorCode.DOCTOR_ALREADY_EXISTS);
            }
        }

        // User 계정 생성
        User user = User.create(
                request.email(),
                passwordEncoder.encode(request.password()),
                request.role()
        );

        // 데이터베이스에 User 저장
        // 같은 이메일로 동시에 가입하면 사전 확인을 함께 통과하므로, 유니크 제약 위반을 이메일 중복 오류(409)로 처리
        User savedUser;
        try {
            savedUser = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }

        // 환자인 경우
        if (request.role() == UserRole.PATIENT) {
            return signupPatient(savedUser, request.patient());
        } else {
            // 의사인 경우
            return signupDoctor(savedUser, hospital, request.doctor());
        }
    }

    // 회원탈퇴
    public WithdrawResponse withdraw(Long userId, WithdrawRequest request) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        // 탈퇴 요청 비밀번호가 현재 사용자의 비밀번호와 일치하는지 확인
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new BusinessException(ErrorCode.INVALID_PASSWORD);
        }

        LocalDateTime now = LocalDateTime.now(clock);
        user.withdraw(now);

        // 환자 프로필은 선택 정보이므로 존재하는 경우에만 함께 탈퇴 처리
        patientRepository.findByUserId(userId)
                .ifPresent(patient -> patient.softDelete(now));

        // 의사 프로필도 존재하는 경우 함께 탈퇴 처리
        doctorRepository.findByUserId(userId)
                .ifPresent(doctor -> doctor.softDelete(now));

        refreshTokenService.revokeAll(userId);

        return WithdrawResponse.from(user);
    }

    // 역할과 전달된 프로필 정보 일치 여부 확인
    private void validateSignupProfile(SignupRequest request) {

        // 환자 검증
        boolean invalidPatientProfile = request.role() == UserRole.PATIENT
                && (request.patient() == null || request.doctor() != null);

        // 의사 검증
        boolean invalidDoctorProfile = request.role() == UserRole.DOCTOR
                && (request.doctor() == null || request.patient() != null);

        if (invalidPatientProfile || invalidDoctorProfile) {
            throw new BusinessException(ErrorCode.INVALID_SIGNUP_PROFILE);
        }
    }

    // 환자 회원가입
    private SignupResponse signupPatient(User user, PatientSignupRequest request) {

        // Patient 중복 확인
        if (patientRepository.existsByUserId(user.getId())) {
            throw new BusinessException(ErrorCode.PATIENT_ALREADY_EXISTS);
        }

        // Patient 엔티티 생성
        Patient patient = Patient.create(
                user,
                request.name(),
                request.birth(),
                request.gender(),
                request.phone().replace("-", "")
        );

        // Patient 저장
        Patient savedPatient = patientRepository.save(patient);

        return SignupResponse.from(user, savedPatient);
    }

    // 의사 회원가입
    private SignupResponse signupDoctor(
            User user,
            Hospital hospital,
            DoctorSignupRequest request
    ) {
        Doctor doctor = Doctor.create(
                user,
                hospital,
                request.name(),
                request.licenseNumber(),
                request.specialty()
        );
        // 같은 면허번호로 동시에 가입하면 사전 확인을 함께 통과하므로, 유니크 제약 위반을 면허번호 중복 오류(409)로 처리
        Doctor savedDoctor;
        try {
            savedDoctor = doctorRepository.saveAndFlush(doctor);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.DOCTOR_ALREADY_EXISTS);
        }

        return SignupResponse.from(user, savedDoctor);
    }
}
