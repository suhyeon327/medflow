package com.medflow.doctor.repository;

import com.medflow.doctor.entity.Doctor;
import com.medflow.doctor.entity.DoctorSchedule;
import com.medflow.doctor.entity.DoctorScheduleStatus;
import com.medflow.hospital.entity.Hospital;
import com.medflow.user.entity.User;
import com.medflow.user.entity.UserRole;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class DoctorScheduleRepositoryTest {

    private static final LocalDate SCHEDULE_DATE = LocalDate.of(2026, 8, 10);

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private DoctorScheduleRepository doctorScheduleRepository;

    private Doctor doctor;

    @BeforeEach
    void setUp() {
        Hospital hospital = Hospital.create(
                "스케줄 테스트 병원", "서울시 강남구", "서울", "02-1234-5678"
        );
        entityManager.persist(hospital);

        User user = User.create("schedule-doctor@test.com", "password", UserRole.DOCTOR);
        entityManager.persist(user);

        doctor = Doctor.create(user, hospital, "스케줄 의사", "SCHEDULE-LICENSE");
        entityManager.persist(doctor);
        entityManager.flush();
    }

    @Test
    void existsOverlappingSchedule_returnsTrueForSameStartTime() {
        persistSchedule(LocalTime.of(9, 0), LocalTime.of(9, 30));

        boolean exists = doctorScheduleRepository.existsOverlappingSchedule(
                doctor.getId(), SCHEDULE_DATE, LocalTime.of(9, 0), LocalTime.of(9, 30)
        );

        assertThat(exists).isTrue();
    }

    @Test
    void existsOverlappingSchedule_returnsTrueForPartialOverlap() {
        persistSchedule(LocalTime.of(9, 15), LocalTime.of(9, 45));

        boolean exists = doctorScheduleRepository.existsOverlappingSchedule(
                doctor.getId(), SCHEDULE_DATE, LocalTime.of(9, 0), LocalTime.of(9, 30)
        );

        assertThat(exists).isTrue();
    }

    @Test
    void existsOverlappingSchedule_returnsTrueWhenNewScheduleIsInsideExistingSchedule() {
        persistSchedule(LocalTime.of(9, 0), LocalTime.of(10, 0));

        boolean exists = doctorScheduleRepository.existsOverlappingSchedule(
                doctor.getId(), SCHEDULE_DATE, LocalTime.of(9, 15), LocalTime.of(9, 45)
        );

        assertThat(exists).isTrue();
    }

    @Test
    void existsOverlappingSchedule_returnsTrueWhenNewScheduleContainsExistingSchedule() {
        persistSchedule(LocalTime.of(9, 15), LocalTime.of(9, 45));

        boolean exists = doctorScheduleRepository.existsOverlappingSchedule(
                doctor.getId(), SCHEDULE_DATE, LocalTime.of(9, 0), LocalTime.of(10, 0)
        );

        assertThat(exists).isTrue();
    }

    @Test
    void existsOverlappingSchedule_returnsFalseForAdjacentSchedule() {
        persistSchedule(LocalTime.of(9, 0), LocalTime.of(9, 30));

        boolean exists = doctorScheduleRepository.existsOverlappingSchedule(
                doctor.getId(), SCHEDULE_DATE, LocalTime.of(9, 30), LocalTime.of(10, 0)
        );

        assertThat(exists).isFalse();
    }

    @Test
    void saveAndFlush_rejectsSameDoctorDateAndStartTime() {
        persistSchedule(LocalTime.of(9, 0), LocalTime.of(9, 30));
        DoctorSchedule duplicatedSchedule = DoctorSchedule.create(
                doctor, SCHEDULE_DATE, LocalTime.of(9, 0), LocalTime.of(10, 0)
        );

        assertThatThrownBy(() -> doctorScheduleRepository.saveAndFlush(duplicatedSchedule))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findUpcomingByDoctorIdAndStatus_returnsOnlySchedulesAfterCurrentTime() {
        persistSchedule(SCHEDULE_DATE.minusDays(1), LocalTime.of(14, 0), LocalTime.of(14, 30));
        persistSchedule(LocalTime.of(9, 0), LocalTime.of(9, 30));
        persistSchedule(LocalTime.of(10, 0), LocalTime.of(10, 30));
        persistSchedule(LocalTime.of(11, 0), LocalTime.of(11, 30));
        persistSchedule(SCHEDULE_DATE.plusDays(1), LocalTime.of(8, 0), LocalTime.of(8, 30));

        // 현재 시각: 2026-08-10 10:00
        var schedules = doctorScheduleRepository.findUpcomingByDoctorIdAndStatus(
                doctor.getId(), DoctorScheduleStatus.AVAILABLE, SCHEDULE_DATE, LocalTime.of(10, 0)
        );

        assertThat(schedules)
                .extracting(DoctorSchedule::getDate, DoctorSchedule::getStartTime)
                .containsExactlyInAnyOrder(
                        tuple(SCHEDULE_DATE, LocalTime.of(11, 0)),
                        tuple(SCHEDULE_DATE.plusDays(1), LocalTime.of(8, 0))
                );
    }

    @Test
    void findUpcomingByDoctorIdAndStatusAndDate_excludesPastSchedulesOfRequestedDate() {
        persistSchedule(LocalTime.of(9, 0), LocalTime.of(9, 30));
        persistSchedule(LocalTime.of(11, 0), LocalTime.of(11, 30));
        persistSchedule(SCHEDULE_DATE.plusDays(1), LocalTime.of(8, 0), LocalTime.of(8, 30));

        // 현재 시각: 2026-08-10 10:00
        var schedules = doctorScheduleRepository.findUpcomingByDoctorIdAndStatusAndDate(
                doctor.getId(), DoctorScheduleStatus.AVAILABLE, SCHEDULE_DATE,
                SCHEDULE_DATE, LocalTime.of(10, 0)
        );

        assertThat(schedules)
                .extracting(DoctorSchedule::getStartTime)
                .containsExactly(LocalTime.of(11, 0));
    }

    @Test
    void findUpcomingByDoctorIdAndStatusAndDate_returnsEmptyForPastDate() {
        persistSchedule(LocalTime.of(11, 0), LocalTime.of(11, 30));

        // 현재 시각: 2026-08-11 09:00
        var schedules = doctorScheduleRepository.findUpcomingByDoctorIdAndStatusAndDate(
                doctor.getId(), DoctorScheduleStatus.AVAILABLE, SCHEDULE_DATE,
                SCHEDULE_DATE.plusDays(1), LocalTime.of(9, 0)
        );

        assertThat(schedules).isEmpty();
    }

    @Test
    void saveAndFlush_allowsSameStartTimeAfterScheduleIsDeleted() {
        DoctorSchedule deleted = persistSchedule(LocalTime.of(9, 0), LocalTime.of(9, 30));
        deleted.delete();
        entityManager.flush();

        DoctorSchedule recreated = doctorScheduleRepository.saveAndFlush(
                DoctorSchedule.create(doctor, SCHEDULE_DATE, LocalTime.of(9, 0), LocalTime.of(9, 30))
        );

        assertThat(recreated.getId()).isNotNull();
    }

    @Test
    void existsOverlappingSchedule_ignoresDeletedSchedule() {
        DoctorSchedule deleted = persistSchedule(LocalTime.of(9, 0), LocalTime.of(9, 30));
        deleted.delete();
        entityManager.flush();

        boolean exists = doctorScheduleRepository.existsOverlappingSchedule(
                doctor.getId(), SCHEDULE_DATE, LocalTime.of(9, 0), LocalTime.of(9, 30)
        );

        assertThat(exists).isFalse();
    }

    @Test
    void findOwnScheduleForUpdate_returnsOnlyOwnNotDeletedSchedule() {
        DoctorSchedule own = persistSchedule(LocalTime.of(9, 0), LocalTime.of(9, 30));
        DoctorSchedule deleted = persistSchedule(LocalTime.of(10, 0), LocalTime.of(10, 30));
        deleted.delete();
        entityManager.flush();
        Long ownerUserId = doctor.getUser().getId();

        assertThat(doctorScheduleRepository.findOwnScheduleForUpdate(own.getId(), ownerUserId)).isPresent();
        assertThat(doctorScheduleRepository.findOwnScheduleForUpdate(own.getId(), ownerUserId + 999)).isEmpty();
        assertThat(doctorScheduleRepository.findOwnScheduleForUpdate(deleted.getId(), ownerUserId)).isEmpty();
    }

    @Test
    void findByDoctorIdAndStatusNot_excludesDeletedSchedule() {
        persistSchedule(LocalTime.of(9, 0), LocalTime.of(9, 30));
        DoctorSchedule deleted = persistSchedule(LocalTime.of(10, 0), LocalTime.of(10, 30));
        deleted.delete();
        entityManager.flush();

        var schedules = doctorScheduleRepository.findByDoctorIdAndStatusNot(
                doctor.getId(), DoctorScheduleStatus.DELETED
        );

        assertThat(schedules)
                .extracting(DoctorSchedule::getStartTime)
                .containsExactly(LocalTime.of(9, 0));
    }

    private DoctorSchedule persistSchedule(LocalTime startTime, LocalTime endTime) {
        return persistSchedule(SCHEDULE_DATE, startTime, endTime);
    }

    private DoctorSchedule persistSchedule(LocalDate date, LocalTime startTime, LocalTime endTime) {
        return doctorScheduleRepository.saveAndFlush(
                DoctorSchedule.create(doctor, date, startTime, endTime)
        );
    }
}
