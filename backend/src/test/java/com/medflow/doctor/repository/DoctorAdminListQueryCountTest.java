package com.medflow.doctor.repository;

import com.medflow.doctor.entity.Doctor;
import com.medflow.doctor.entity.DoctorStatus;
import com.medflow.hospital.entity.Hospital;
import com.medflow.user.entity.User;
import com.medflow.user.entity.UserRole;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// 관리자 의사 목록에서 병원 이름을 함께 보여줄 때 실행되는 SQL 수를 검증
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class DoctorAdminListQueryCountTest {

    private static final int HOSPITAL_COUNT = 5;

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private Statistics statistics;

    @BeforeEach
    void setUp() {
        // 의사마다 소속 병원이 달라 병원 조회가 의사 수만큼 필요한 상황
        for (int i = 1; i <= HOSPITAL_COUNT; i++) {
            Hospital hospital = Hospital.create("쿼리 테스트 병원 " + i, "서울시 강남구", "서울", "02-0000-000" + i);
            entityManager.persist(hospital);

            User user = User.create("query-doctor" + i + "@test.com", "password", UserRole.DOCTOR);
            entityManager.persist(user);
            entityManager.persist(Doctor.create(user, hospital, "의사" + i, "QUERY-LICENSE-" + i));
        }
        entityManager.flush();
        entityManager.clear();

        statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
    }

    @Test
    void findAllByStatus_loadsHospitalsInSingleQuery() {
        Page<Doctor> doctors = doctorRepository.findAllByStatus(DoctorStatus.PENDING, PageRequest.of(0, 20));

        assertSingleQueryWithHospitalNames(doctors.getContent());
    }

    @Test
    void findAll_loadsHospitalsInSingleQuery() {
        Page<Doctor> doctors = doctorRepository.findAll(PageRequest.of(0, 20));

        assertSingleQueryWithHospitalNames(doctors.getContent());
    }

    private void assertSingleQueryWithHospitalNames(List<Doctor> doctors) {
        // 응답 DTO와 같이 병원 이름에 접근
        List<String> hospitalNames = doctors.stream()
                .map(doctor -> doctor.getHospital().getName())
                .toList();

        assertThat(hospitalNames).hasSize(HOSPITAL_COUNT);
        // 첫 페이지에서 결과가 페이지 크기보다 적으면 개수 쿼리는 생략되므로 목록 쿼리 1번만 실행되어야 함
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
    }
}
