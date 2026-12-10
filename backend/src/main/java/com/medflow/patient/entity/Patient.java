package com.medflow.patient.entity;

import com.medflow.common.entity.BaseEntity;
import com.medflow.user.entity.User;
import com.medflow.user.entity.UserStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Entity
@Getter
@Table(name = "patients")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Patient extends BaseEntity {

    // 전화번호 입력 형식 - 하이픈은 선택이며, 저장 시에는 하이픈을 제거한 숫자 10~11자리로 저장
    public static final String PHONE_REGEXP = "^\\d{3}-?\\d{3,4}-?\\d{4}$";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            unique = true
    )
    private User user;

    @Column(name = "name", nullable = false, length = 50)
    private String name;

    @Column(name = "birth",nullable = false)
    private LocalDate birth;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender",nullable = false, length = 10)
    private Gender gender;

    @Column(name = "phone",nullable = false, length = 11)
    private String phone;

    private Patient(
            User user,
            String name,
            LocalDate birth,
            Gender gender,
            String phone
    ) {
        this.user = user;
        this.name = name;
        this.birth = birth;
        this.gender = gender;
        this.phone = normalizePhone(phone);
    }

    public static Patient create(
            User user,
            String name,
            LocalDate birth,
            Gender gender,
            String phone
    ) {
        return new Patient(user, name, birth, gender, phone);
    }

    public void update(
            String name,
            LocalDate birth,
            Gender gender,
            String phone
    ) {
        this.name = name;
        this.birth = birth;
        this.gender = gender;
        this.phone = normalizePhone(phone);
    }

    // 회원가입과 프로필 수정 모두 같은 형식(숫자만)으로 저장되도록 하이픈 제거
    private static String normalizePhone(String phone) {
        return phone == null ? null : phone.replace("-", "");
    }
}
