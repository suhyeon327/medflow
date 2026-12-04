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

    @Column(name = "introduction", length = 1000)
    private String introduction;

    @Column(name = "contact", length = 20)
    private String contact;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DoctorStatus status;

    private Doctor(
            User user,
            Hospital hospital,
            String name,
            String licenseNumber,
            String specialty,
            String introduction,
            String contact
    ) {
        this.user = user;
        this.hospital = hospital;
        this.name = name;
        this.licenseNumber = licenseNumber;
        this.specialty = specialty;
        this.introduction = introduction;
        this.contact = contact;
        this.status = DoctorStatus.PENDING;
    }

    public static Doctor create(
            User user,
            Hospital hospital,
            String name,
            String licenseNumber,
            String specialty,
            String introduction,
            String contact
    ) {
        return new Doctor(user, hospital, name, licenseNumber, specialty, introduction, contact);
    }

    public static Doctor create(
            User user,
            Hospital hospital,
            String name,
            String licenseNumber
    ) {
        return create(user, hospital, name, licenseNumber, null, null, null);
    }

    // 의사 정보 수정
    public void update(
            Hospital hospital,
            String name,
            String licenseNumber,
            String specialty,
            String introduction,
            String contact
    ) {
        boolean certificationChanged = this.hospital != hospital
                || !this.name.equals(name)
                || !this.licenseNumber.equals(licenseNumber);

        if (this.status != DoctorStatus.PENDING && certificationChanged) {
            throw new BusinessException(ErrorCode.INVALID_DOCTOR_STATUS);
        }

        if (this.status == DoctorStatus.PENDING) {
            this.hospital = hospital;
            this.name = name;
            this.licenseNumber = licenseNumber;
        }
        this.specialty = specialty;
        this.introduction = introduction;
        this.contact = contact;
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
