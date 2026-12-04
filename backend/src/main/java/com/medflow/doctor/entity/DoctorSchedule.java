package com.medflow.doctor.entity;

import com.medflow.common.entity.BaseEntity;
import com.medflow.common.exception.BusinessException;
import com.medflow.common.exception.ErrorCode;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;

@Getter
@Entity
@Table(
        name = "doctor_schedules",
        // 삭제된 스케줄은 active_start_time이 NULL이라 유니크 제약에서 제외됨
        uniqueConstraints = @UniqueConstraint(
                name = "uk_doctor_schedule_doctor_date_active_start",
                columnNames = {"doctor_id", "date", "active_start_time"}
        )
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DoctorSchedule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_id")
    private Doctor doctor;   // 담당 의사

    private LocalDate date;   // 진료 날짜

    private LocalTime startTime;   // 진료 시작 시간

    private LocalTime endTime;   // 진료 종료 시간

    // 삭제되지 않은 스케줄의 시작 시간 (DB가 계산하는 생성 컬럼)
    @Column(
            name = "active_start_time",
            insertable = false,
            updatable = false,
            columnDefinition = "time(6) GENERATED ALWAYS AS (case when status <> 'DELETED' then start_time end) STORED"
    )
    private LocalTime activeStartTime;

    @Enumerated(EnumType.STRING)
    private DoctorScheduleStatus status;   // 예약 상태

    // 진료 스케줄 등록
    public static DoctorSchedule create(
            Doctor doctor,
            LocalDate date,
            LocalTime startTime,
            LocalTime endTime
    ) {
        DoctorSchedule doctorSchedule = new DoctorSchedule();

        doctorSchedule.doctor = doctor;
        doctorSchedule.date = date;
        doctorSchedule.startTime = startTime;
        doctorSchedule.endTime = endTime;
        doctorSchedule.status = DoctorScheduleStatus.AVAILABLE;

        return doctorSchedule;
    }

    // 예약 처리
    public void reserve() {

        if (status != DoctorScheduleStatus.AVAILABLE) {
            throw new BusinessException(ErrorCode.SCHEDULE_NOT_AVAILABLE);
        }

        this.status = DoctorScheduleStatus.RESERVED;
    }

    // 예약 취소 후 복구
    public void release() {

        this.status = DoctorScheduleStatus.AVAILABLE;
    }

    // 스케줄 삭제: 예약 이력을 보존하기 위해 행은 남기고 상태만 변경
    public void delete() {

        if (status != DoctorScheduleStatus.AVAILABLE) {
            throw new BusinessException(ErrorCode.SCHEDULE_NOT_DELETABLE);
        }

        this.status = DoctorScheduleStatus.DELETED;
    }

}
