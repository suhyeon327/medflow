package com.medflow.doctor.repository;

import com.medflow.doctor.entity.DoctorSchedule;
import com.medflow.doctor.entity.DoctorScheduleStatus;
import com.medflow.doctor.entity.DoctorStatus;
import com.medflow.hospital.entity.HospitalStatus;
import com.medflow.user.entity.UserStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public interface DoctorScheduleRepository extends JpaRepository<DoctorSchedule, Long> {

    // 현재 예약 가능한 진료 스케줄을 잠금 조회
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select ds
            from DoctorSchedule ds
            join fetch ds.doctor d
            join fetch d.user u
            join fetch d.hospital h
            where ds.id = :scheduleId
              and ds.status = :scheduleStatus
              and d.status = :doctorStatus
              and u.status = :userStatus
              and h.status = :hospitalStatus
              and (ds.date > :currentDate
                or (ds.date = :currentDate and ds.startTime > :currentTime))
            """)
    Optional<DoctorSchedule> findReservableScheduleForUpdate(
            @Param("scheduleId") Long scheduleId,
            @Param("scheduleStatus") DoctorScheduleStatus scheduleStatus,
            @Param("doctorStatus") DoctorStatus doctorStatus,
            @Param("userStatus") UserStatus userStatus,
            @Param("hospitalStatus") HospitalStatus hospitalStatus,
            @Param("currentDate") LocalDate currentDate,
            @Param("currentTime") LocalTime currentTime
    );

    // 동일 의사와 날짜에 겹치는 진료 스케줄 존재 여부
    @Query("""
            select (count(ds) > 0)
            from DoctorSchedule ds
            where ds.doctor.id = :doctorId
              and ds.date = :date
              and ds.status <> com.medflow.doctor.entity.DoctorScheduleStatus.DELETED
              and ds.startTime < :endTime
              and ds.endTime > :startTime
            """)
    boolean existsOverlappingSchedule(
            @Param("doctorId") Long doctorId,
            @Param("date") LocalDate date,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime
    );

    // 본인 스케줄을 잠금 조회 (삭제와 예약 생성이 동시에 처리되지 않도록)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select ds
            from DoctorSchedule ds
            where ds.id = :scheduleId
              and ds.doctor.user.id = :userId
              and ds.status <> com.medflow.doctor.entity.DoctorScheduleStatus.DELETED
            """)
    Optional<DoctorSchedule> findOwnScheduleForUpdate(
            @Param("scheduleId") Long scheduleId,
            @Param("userId") Long userId
    );

    List<DoctorSchedule> findByDoctorIdAndStatusNot(Long doctorId, DoctorScheduleStatus status);

    List<DoctorSchedule> findByDoctorIdAndDateAndStatusNot(
            Long doctorId,
            LocalDate date,
            DoctorScheduleStatus status
    );

    // 현재 시각 이후의 진료 스케줄 조회
    @Query("""
            select ds
            from DoctorSchedule ds
            where ds.doctor.id = :doctorId
              and ds.status = :status
              and (ds.date > :currentDate
                or (ds.date = :currentDate and ds.startTime > :currentTime))
            """)
    List<DoctorSchedule> findUpcomingByDoctorIdAndStatus(
            @Param("doctorId") Long doctorId,
            @Param("status") DoctorScheduleStatus status,
            @Param("currentDate") LocalDate currentDate,
            @Param("currentTime") LocalTime currentTime
    );

    // 특정 날짜에서 현재 시각 이후의 진료 스케줄 조회
    @Query("""
            select ds
            from DoctorSchedule ds
            where ds.doctor.id = :doctorId
              and ds.status = :status
              and ds.date = :date
              and (ds.date > :currentDate
                or (ds.date = :currentDate and ds.startTime > :currentTime))
            """)
    List<DoctorSchedule> findUpcomingByDoctorIdAndStatusAndDate(
            @Param("doctorId") Long doctorId,
            @Param("status") DoctorScheduleStatus status,
            @Param("date") LocalDate date,
            @Param("currentDate") LocalDate currentDate,
            @Param("currentTime") LocalTime currentTime
    );
}
