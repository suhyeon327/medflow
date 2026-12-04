package com.medflow.doctor.entity;

import com.medflow.common.entity.BaseEntity;
import com.medflow.common.exception.BusinessException;
import com.medflow.common.exception.ErrorCode;
import com.medflow.hospital.entity.Hospital;
import com.medflow.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "doctors")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Doctor extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hospital_id", nullable = false)
    private Hospital hospital;

//    @ManyToOne(fetch = FetchType.LAZY)
//    @JoinColumn(name = "department_id", nullable = false, unique = true)
//    private Department department;

    @Column(name = "name", nullable = false, length = 50)
    private String name;

    @Column(name = "license_number", nullable = false, unique = true, length = 30)
    private String licenseNumber;

    @Column(name = "specialty", length = 100)
    private String specialty;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DoctorStatus status;

    private Doctor(
            User user,
            Hospital hospital,
            String name,
            String licenseNumber,
            String specialty
    ) {
        this.user = user;
        this.hospital = hospital;
        this.name = name;
        this.licenseNumber = licenseNumber;
        this.specialty = specialty;
        this.status = DoctorStatus.PENDING;
    }

    public static Doctor create(
            User user,
            Hospital hospital,
            String name,
            String licenseNumber,
            String specialty
    ) {
        return new Doctor(user, hospital, name, licenseNumber, specialty);
    }

    public static Doctor create(
            User user,
            Hospital hospital,
            String name,
            String licenseNumber
    ) {
        return create(user, hospital, name, licenseNumber, null);
    }

    // 의사 정보 수정: 승인된 정보는 변경할 수 없으므로 승인 대기 또는 거절 상태에서만 가능
    public void update(
            Hospital hospital,
            String name,
            String licenseNumber,
            String specialty
    ) {
        if (this.status != DoctorStatus.PENDING && this.status != DoctorStatus.REJECTED) {
            throw new BusinessException(ErrorCode.INVALID_DOCTOR_STATUS);
        }

        this.hospital = hospital;
        this.name = name;
        this.licenseNumber = licenseNumber;
        this.specialty = specialty;
        this.status = DoctorStatus.PENDING;   // 거절된 의사는 정보 수정 시 재신청
    }

    // 관리자의 의사 정보 수정: 승인 주체가 직접 고치므로 상태와 관계없이 가능하고 상태는 유지
    public void updateByAdmin(
            Hospital hospital,
            String name,
            String licenseNumber,
            String specialty
    ) {
        this.hospital = hospital;
        this.name = name;
        this.licenseNumber = licenseNumber;
        this.specialty = specialty;
    }

    // 의사 인증 취소 가능 여부
    public void cancel() {

        if (this.status != DoctorStatus.PENDING) {
            throw new BusinessException(ErrorCode.INVALID_DOCTOR_STATUS);
        }
    }

    public void approve() {

        if (status != DoctorStatus.PENDING) {
            throw new BusinessException(ErrorCode.INVALID_DOCTOR_STATUS);
        }

        this.status = DoctorStatus.ACTIVE;
    }

    public void reject() {

        if (status != DoctorStatus.PENDING) {
            throw new BusinessException(ErrorCode.INVALID_DOCTOR_STATUS);
        }

        this.status = DoctorStatus.REJECTED;
    }
}
