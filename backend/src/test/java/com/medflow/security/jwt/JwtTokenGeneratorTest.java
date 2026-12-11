package com.medflow.security.jwt;

import com.medflow.auth.dto.response.TokenResponse;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.security.Key;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenGeneratorTest {

    private static final String SECRET =
            "bWVkaWxpbmstand0LXNlY3JldC1rZXktZm9yLXRlc3RzLTEyMzQ1Njc4OTA=";

    private final JwtTokenGenerator jwtTokenGenerator = new JwtTokenGenerator(SECRET);

    @Test
    void createToken_issuesAccessAndRefreshTokens() {
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        "patient@example.com",
                        "",
                        List.of(new SimpleGrantedAuthority("ROLE_PATIENT"))
                );

        TokenResponse token = jwtTokenGenerator.createToken(authentication);

        assertThat(token.grantType()).isEqualTo("Bearer");
        assertThat(token.accessToken()).isNotBlank();
        assertThat(token.refreshToken()).isNotBlank();
        assertThat(token.accessToken()).isNotEqualTo(token.refreshToken());

        Claims accessClaims = parse(token.accessToken());
        Claims refreshClaims = parse(token.refreshToken());
        assertThat(accessClaims.getSubject()).isEqualTo("patient@example.com");
        assertThat(accessClaims.get("auth", String.class)).isEqualTo("ROLE_PATIENT");
        assertThat(accessClaims.getExpiration()).isAfter(accessClaims.getIssuedAt() == null
                ? new java.util.Date()
                : accessClaims.getIssuedAt());
        assertThat(refreshClaims.getExpiration()).isAfter(accessClaims.getExpiration());
    }

    // 같은 초에 여러 사용자가 로그인해도 refresh token은 서로 달라야 한다 (DB 유니크 제약)
    @Test
    void createToken_issuesUniqueRefreshTokensWithinSameSecond() {
        UsernamePasswordAuthenticationToken patient =
                new UsernamePasswordAuthenticationToken(
                        "patient@example.com", "", List.of(new SimpleGrantedAuthority("ROLE_PATIENT")));
        UsernamePasswordAuthenticationToken doctor =
                new UsernamePasswordAuthenticationToken(
                        "doctor@example.com", "", List.of(new SimpleGrantedAuthority("ROLE_DOCTOR")));

        TokenResponse first = jwtTokenGenerator.createToken(patient);
        TokenResponse second = jwtTokenGenerator.createToken(doctor);
        TokenResponse third = jwtTokenGenerator.createToken(patient);

        assertThat(List.of(first.refreshToken(), second.refreshToken(), third.refreshToken()))
                .doesNotHaveDuplicates();
        assertThat(parse(first.refreshToken()).getId()).isNotBlank();
    }

    private Claims parse(String token) {
        Key key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET));
        return Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }
}
