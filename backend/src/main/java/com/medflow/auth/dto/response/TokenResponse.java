package com.medflow.auth.dto.response;
import io.swagger.v3.oas.annotations.media.Schema;

// null 값도 생략하지 않고 직렬화되므로 모든 필드는 항상 포함되며 null이 되지 않음
@Schema(requiredProperties = {
        "grantType", "accessToken", "refreshToken"
})
public record TokenResponse(
        String grantType,   // JWT에 대한 인증 타입
        String accessToken,
        String refreshToken
) {
    public static TokenResponse from(String grantType, String accessToken, String refreshToken) {
        return new TokenResponse(grantType, accessToken, refreshToken);
    }
}
