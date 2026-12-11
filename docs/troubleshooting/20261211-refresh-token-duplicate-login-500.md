# 같은 초에 로그인하면 refresh token이 중복되어 로그인이 500으로 실패

#### 1. 문제

<!--
- 어떤 상황에서 어떤 증상이 발생했는지
- 에러 메시지나 로그는 핵심 부분만 발췌
- 재현 조건
-->

* 403·404·409 응답을 실제 서버에서 검증하던 중, 테스트 계정을 연달아 만들고 바로 로그인하는 단계에서 `POST /api/v1/auth/login`이 500(`INTERNAL_SERVER_ERROR`)을 반환했다.
* 서버 로그(핵심 부분):
  ```
  Resolved [org.springframework.dao.DataIntegrityViolationException: could not execute statement
  [Duplicate entry 'eyJhbGciOiJIUzI1NiJ9.eyJleHAiOjE3OTgxMzMzMDV9.fMID...' for key 'refresh_tokens.uk_refresh_token_token']
  [insert into refresh_tokens (created_at,deleted_at,expires_at,token,updated_at,user_id) values (?,?,?,?,?,?)]
  ```
* 재현 조건: 서로 다른 사용자(또는 같은 사용자)가 같은 초 안에 로그인한다. 사용자가 몰리는 시간대에는 실제 사용자에게도 발생할 수 있다.

#### 2. 원인

<!--
- 실제로 확인한 근본 원인 (추측은 "추정"이라고 명시)
- 원인을 어떻게 찾았는지 (로그, 디버깅, 쿼리 확인 등)
-->

* refresh token의 내용(payload)이 만료 시각 `exp` 하나뿐이었다. JWT의 `exp`는 초 단위이고 서명 키도 하나이므로, 같은 초에 발급된 refresh token은 사용자와 관계없이 문자열이 완전히 같았다.
* `refresh_tokens.token` 컬럼에는 유니크 제약(`uk_refresh_token_token`)이 있어, 두 번째 저장이 `DataIntegrityViolationException`으로 실패했다. 이 예외를 처리하는 핸들러가 없어서 `GlobalExceptionHandler#handleException`이 500으로 응답했다.
* 확인 방법: 서버 DEBUG 로그에서 예외와 중복된 토큰 값을 확인했다. 그다음 토큰의 payload를 디코딩해 `{"exp":...}`만 들어 있는 것을 확인했다.
* access token은 `sub`(이메일)가 들어 있어 사용자끼리 겹치지 않고, DB에도 저장하지 않으므로 이 문제와 관계없다.

#### 3. 해결 및 판단

<!--
- 적용한 해결 방법
- 다른 해결 방법이 있었다면 왜 이 방법을 골랐는지
-->

* refresh token을 만들 때 JWT 표준 클레임인 고유 ID(`jti`)에 `UUID.randomUUID()`를 넣었다. 같은 초, 같은 사용자라도 매번 다른 토큰이 발급된다.
* 검토한 다른 방법:
  * 만료 시각을 밀리초 단위로 넣는 방법: JWT `exp`는 표준상 초 단위(NumericDate)이고, 같은 밀리초 안의 충돌 가능성도 남는다.
  * 유니크 제약 예외를 잡아 토큰을 다시 발급하는 방법: 원인(토큰 값이 겹침)을 고치지 않고 우회하는 것이라 제외했다.
* 영향 범위: 재발급·로그아웃은 토큰 문자열로 DB를 조회하고 서명·만료만 검증하므로, 클레임이 하나 늘어도 동작이 바뀌지 않는다. 토큰 길이는 89자에서 약 140자로 늘지만 컬럼 길이(255자) 안이다. 이미 발급된 `jti` 없는 토큰도 그대로 사용할 수 있다.

#### 4. 검증

<!--
- 해결을 어떻게 확인했는지 (테스트 코드, 재현 시나리오, 로그 등)
- 실행한 테스트와 결과
-->

* 단위 테스트 `JwtTokenGeneratorTest.createToken_issuesUniqueRefreshTokensWithinSameSecond` 추가
  * 수정 전 코드: 실패. 연달아 발급한 2번째와 3번째 refresh token이 같은 값으로 나왔다(`Found duplicate(s)`).
  * 수정 후 코드: 통과
* 관련 테스트(`com.medflow.security.*`, `com.medflow.auth.*`) 52개 모두 통과
* 실제 서버(dev 프로필, `-x test`로 실행): 테스트 환자 계정 8개가 동시에 로그인(Barrier로 같은 순간에 요청)하는 것을 3회 반복했다.
  * 24건 모두 200, 회차마다 refresh token 8개가 모두 서로 달랐다.
  * 새 형식 토큰으로 재발급(`/auth/reissue`) 200, 로그아웃(`/auth/logout`) 200
  * 검증 후 테스트 계정은 탈퇴 처리했다.

측정 환경

<!-- 측정하지 않은 항목은 지우지 말고 "확인 필요"로 적는다 -->

* 실행 환경: 로컬 PC(Windows 11 Home), Intel Core i5-1135G7 2.40GHz, 메모리 8GB, Java 21, Spring Boot dev 프로필(`-x test`로 빌드한 jar 실행)
* DB: MySQL 8.4.13, 로컬 Docker 컨테이너(`medflow-mysql`)
* 데이터 규모: 동시 로그인용 테스트 환자 계정 8개. 전체 테이블별 데이터 건수는 확인 필요
* 측정 도구: Python 스크립트(`urllib` + `threading.Barrier`로 동시 요청), JUnit 단위 테스트
* 측정 조건: 동시 사용자 8명이 같은 순간에 로그인 요청, 3회 반복(총 24건), 워밍업 없음
* 측정 지표: 로그인 HTTP 상태 코드, 회차별 발급된 refresh token의 중복 여부. 응답 시간은 측정하지 않음

#### 5. 결과

<!--
- 해결 후 달라진 점 (수치는 실제 측정값만)
- 같은 문제를 막기 위해 추가한 것 (테스트, 검증 로직 등)
-->

* 같은 초에 여러 사용자가 로그인해도 500 없이 모두 로그인된다(위 동시 로그인 검증 24/24 성공).
* refresh token 고유성을 확인하는 단위 테스트를 추가해 같은 문제가 다시 생기지 않도록 했다.
* 남은 확인 사항: 유니크 제약 위반이 다른 원인으로 생길 때도 500으로 응답하는 구조는 그대로다. UUID 충돌 확률은 사실상 0이라 이번 수정에서는 별도로 처리하지 않았다.

관련 코드

<!-- 파일 경로 + 핵심 부분만 발췌. 가능하면 수정 전/후를 함께. 커밋/PR 링크가 있으면 추가 -->

* `backend/src/main/java/com/medflow/security/jwt/JwtTokenGenerator.java`
  ```java
  // 수정 전
  String refreshToken = Jwts.builder()
          .setExpiration(new Date(now + 1209600000))   // 14일 = 1209600000
          .signWith(key, SignatureAlgorithm.HS256)
          .compact();

  // 수정 후
  String refreshToken = Jwts.builder()
          .setId(UUID.randomUUID().toString())   // 고유 ID(jti), 같은 초에 발급해도 토큰이 겹치지 않도록 함
          .setExpiration(new Date(now + 1209600000))   // 14일 = 1209600000
          .signWith(key, SignatureAlgorithm.HS256)
          .compact();
  ```
* `backend/src/test/java/com/medflow/security/jwt/JwtTokenGeneratorTest.java` (`createToken_issuesUniqueRefreshTokensWithinSameSecond` 추가)
* `backend/src/main/java/com/medflow/auth/token/entity/RefreshToken.java` (`uk_refresh_token_token` 유니크 제약)
