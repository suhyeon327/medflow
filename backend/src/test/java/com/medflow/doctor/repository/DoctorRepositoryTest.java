package com.medflow.doctor.repository;

import com.medflow.doctor.entity.Doctor;
import com.medflow.doctor.entity.DoctorStatus;
import com.medflow.hospital.dto.projection.HospitalDoctorProjection;
import com.medflow.hospital.entity.Hospital;
import com.medflow.user.entity.User;
import com.medflow.user.entity.UserRole;
import com.medflow.user.entity.UserStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class DoctorRepositoryTest {

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private EntityManager entityManager;

    private Hospital firstHospital;
    private Hospital secondHospital;
    private Hospital otherHospital;
    private int sequence;

    @BeforeEach
    void setUp() {
        firstHospital = persistHospital("첫째 병원");
        secondHospital = persistHospital("둘째 병원");
        otherHospital = persistHospital("조회 대상이 아닌 병원");
    }

    @Test
    void findHospitalDoctorProjections_returnsOnlyApprovedDoctorsOfActiveUsersInRequestedHospitals() {
        persistApprovedDoctor(firstHospital, "내과");
        persistApprovedDoctor(firstHospital, "외과");
        persistDoctor(firstHospital, "피부과");
        persistRejectedDoctor(firstHospital, "안과");
        persistApprovedDoctorOfWithdrawnUser(firstHospital, "정형외과");
        persistApprovedDoctor(secondHospital, "소아과");
        persistApprovedDoctor(otherHospital, "치과");
        flushAndClear();

        List<HospitalDoctorProjection> doctors = doctorRepository.findHospitalDoctorProjections(
                List.of(firstHospital.getId(), secondHospital.getId()),
                DoctorStatus.ACTIVE,
                UserStatus.ACTIVE
        );

        assertThat(doctors)
                .extracting(HospitalDoctorProjection::getHospitalId, HospitalDoctorProjection::getSpecialty)
                .containsExactlyInAnyOrder(
                        tuple(firstHospital.getId(), "내과"),
                        tuple(firstHospital.getId(), "외과"),
                        tuple(secondHospital.getId(), "소아과")
                );
    }

    @Test
    void findHospitalDoctorProjections_mapsAliasesToProjectionGetters() {
        persistApprovedDoctor(firstHospital, "내과");
        flushAndClear();

        List<HospitalDoctorProjection> doctors = doctorRepository.findHospitalDoctorProjections(
                List.of(firstHospital.getId()),
                DoctorStatus.ACTIVE,
                UserStatus.ACTIVE
        );

        assertThat(doctors).hasSize(1);
        assertThat(doctors.getFirst().getHospitalId()).isEqualTo(firstHospital.getId());
        assertThat(doctors.getFirst().getSpecialty()).isEqualTo("내과");
    }

    @Test
    void findHospitalDoctorProjections_includesApprovedDoctorWithoutSpecialty() {
        persistApprovedDoctor(firstHospital, "내과");
        persistApprovedDoctor(firstHospital, null);
        flushAndClear();

        List<HospitalDoctorProjection> doctors = doctorRepository.findHospitalDoctorProjections(
                List.of(firstHospital.getId()),
                DoctorStatus.ACTIVE,
                UserStatus.ACTIVE
        );

        assertThat(doctors)
                .extracting(HospitalDoctorProjection::getSpecialty)
                .containsExactlyInAnyOrder("내과", null);
    }

    private Hospital persistHospital(String name) {
        Hospital hospital = Hospital.create(name, "서울시 강남구", "서울", "02-1234-5678");
        entityManager.persist(hospital);
        return hospital;
    }

    private Doctor persistDoctor(Hospital hospital, String specialty) {
        sequence++;
        User user = User.create("projection-doctor" + sequence + "@test.com", "password", UserRole.DOCTOR);
        entityManager.persist(user);

        Doctor doctor = Doctor.create(
                user, hospital, "의사" + sequence, "PROJECTION-LICENSE-" + sequence,
                specialty
        );
        entityManager.persist(doctor);
        return doctor;
    }

    private void persistApprovedDoctor(Hospital hospital, String specialty) {
        persistDoctor(hospital, specialty).approve();
    }

    private void persistRejectedDoctor(Hospital hospital, String specialty) {
        persistDoctor(hospital, specialty).reject();
    }

    private void persistApprovedDoctorOfWithdrawnUser(Hospital hospital, String specialty) {
        Doctor doctor = persistDoctor(hospital, specialty);
        doctor.approve();
        doctor.getUser().withdraw(LocalDateTime.now());
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
