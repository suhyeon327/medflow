package com.medflow.user.dto.response;

import com.medflow.user.entity.User;

import java.time.LocalDateTime;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되며 null이 되지 않음
@Schema(requiredProperties = {
        "id", "deleteAt", "message"
})
public record WithdrawResponse(
        Long id,
        LocalDateTime deleteAt,
        String message
) {
    public static WithdrawResponse from(User user) {
        return new WithdrawResponse(
                user.getId(),
                user.getDeletedAt(),
                "회원 탈퇴가 완료되었습니다."
        );
    }
}
