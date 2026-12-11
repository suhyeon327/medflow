# 요청값 검증 400 응답의 필드별 메시지를 OpenAPI에 문서화하는 방식 선택

# 1. 배경 및 문제 상황

- MCP 서버로 OpenAPI 문서를 조회해 문진 생성 API(`POST /api/v1/questionnaires`) 명세를 정리하자, 아래 항목이 "명세로 확인할 수 없음"으로 나왔다.
  - 400 응답의 필드별 오류 메시지 전체 목록: 예시가 "예약 ID는 필수입니다." 하나뿐이었다.
  - 500 같은 서버 오류 응답: 명세에 정의되어 있지 않았다.
  - 성공 응답에서 `data`가 빠질 수 있는지: `data`가 `required`에 없었다.
- 원인
  - 400: `SwaggerConfig.validationMessage()`가 요청 DTO에서 첫 번째 `@NotNull`·`@NotBlank` 필드의 메시지 하나만 예시로 썼다. 실제로는 `GlobalExceptionHandler`가 검증에 실패한 필드 중 하나의 메시지를 반환하므로, 어느 제약 조건의 메시지든 응답될 수 있다.
  - 500: `GlobalExceptionHandler.handleException()`이 모든 API에서 `INTERNAL_SERVER_ERROR`로 응답하지만 문서에는 추가하지 않았다.
  - `data`: `ApiResponse`의 `data`는 실패 응답에서 생략되므로 필수로 표시하지 않았다. 그러나 실패 응답은 이미 별도 스키마(`ErrorApiResponse`)로 문서화되어 있어, 성공 응답 스키마에서는 `data`를 필수로 표시해도 된다.
- 제약 조건: API 동작은 바꾸지 않는다. 오류 응답은 기존 `SwaggerConfig`의 `OperationCustomizer`가 코드 구조를 보고 자동으로 추가하는 구조를 유지한다.
- 요청 DTO마다 메시지를 직접 지정한 경우(`message = "..."`)와 Bean Validation 기본 메시지(`{jakarta.validation.constraints.Size.message}`처럼 `{min}`, `{max}`가 들어가는 메시지)를 쓰는 경우가 섞여 있다. `SignupRequest`처럼 `@Valid`로 중첩된 DTO도 있다.

# 2. 고려한 대안

| 대안 | 장점 | 단점 |
| --- | --- | --- |
| 리플렉션으로 필드의 제약 어노테이션을 읽고 `message` 값을 직접 해석(기존 방식 확장) | 기존 코드 구조와 비슷함 | 기본 메시지의 `{min}`, `{max}` 치환과 EL 표현식(`@DecimalMax` 등)을 직접 구현해야 함. 중첩 DTO(`@Valid`)와 제약 조건 판별도 직접 처리해야 함 |
| 메서드마다 `@ApiResponse(responseCode = "400")`로 예시를 직접 선언 | 문서에 쓸 내용을 자유롭게 정할 수 있음 | 직접 선언한 400이 자동 생성되는 본문 형식 오류·타입 불일치 예시를 덮어씀. DTO 메시지를 바꾸면 문서도 따로 고쳐야 해서 쉽게 어긋남 |
| 실제 검증에 쓰는 `ValidatorFactory`의 메타데이터(`BeanDescriptor`)와 `MessageInterpolator`로 제약 조건마다 예시를 생성 | 실제 검증과 같은 제약 조건 목록과 메시지 해석을 사용함. 기본 메시지 치환, 중첩 DTO(`isCascaded`)를 Bean Validation이 처리함 | 메시지 해석에 쓸 `MessageInterpolator.Context`를 직접 구현해야 함. 검증 대상 값이 없으므로 `${validatedValue}`를 쓰는 메시지는 실제와 다를 수 있음 |

# 3. **최종 결정 및 선택 이유**

#### 결정

`errorResponseCustomizer`가 `ValidatorFactory`를 주입받아, `@Valid @RequestBody` DTO의 모든 제약 조건(중첩 DTO 포함)을 `VALIDATION_ERROR_{필드 경로}_{제약 조건}` 이름의 400 예시로 추가한다. 메시지는 `MessageInterpolator`로 한국어(`Locale.KOREAN`)로 해석한다.

#### **선택 이유**

- 문서와 실제 응답이 어긋나지 않는 것이 목적이므로, 실제 검증과 같은 메타데이터와 메시지 해석기를 쓰는 방식이 가장 맞다.
- 기본 메시지 치환과 중첩 DTO 처리를 직접 구현하지 않아도 된다. `LoginRequest.password`의 `@Size(min = 8, max = 20)`처럼 메시지를 지정하지 않은 제약 조건도 실제 메시지("크기가 8에서 20 사이여야 합니다")로 문서화된다.
- 기존 `addExample()` 흐름에 예시만 추가하므로, 자동 생성되는 본문 형식 오류(`INVALID_BODY`), 415, 타입 불일치 예시가 그대로 유지된다.
- 500과 `data` 필수 표시는 대안 없이 기존 구조(`OperationCustomizer`, `applySuccessWrapper`)에 한 줄씩 추가했다.

# 4. 적용 결과 및 한계

#### **적용 결과**

- 관련 파일
  - `backend/src/main/java/com/medflow/common/config/SwaggerConfig.java`
  - `backend/src/test/java/com/medflow/common/config/SwaggerConfigTest.java`
- 문진 생성 API의 400 예시가 1개에서 제약 조건 수만큼 늘었다(예: `VALIDATION_ERROR_reservationId_NotNull`, `VALIDATION_ERROR_temperature_Digits`).
- 회원가입 API에는 `patient.name`처럼 중첩 DTO의 경로로 예시가 추가된다.
- 모든 API에 500(`INTERNAL_SERVER_ERROR`, "서버 오류가 발생했습니다.") 응답이 추가된다.
- `ApiResponse<Void>`가 아닌 성공 응답 스키마의 `required`에 `data`가 추가된다.
- 성능 수치: 미측정(문서 생성 시점에만 실행되는 코드)

측정 환경

* 실행 환경: 확인 필요
* DB: 확인 필요
* 데이터 규모: 확인 필요
* 측정 도구: 확인 필요
* 측정 조건: 확인 필요
* 측정 지표: 확인 필요

#### **한계 및 후속 고려 사항**

- 실제 응답 메시지는 요청 Locale에 따라 달라질 수 있는데, 문서는 한국어 기준으로 생성한다.
- 검증 대상 값을 `null`로 해석하므로, `${validatedValue}`를 쓰는 메시지가 생기면 문서의 메시지가 실제와 달라진다. 현재 프로젝트에는 없다.
- `List<@Valid Dto>`처럼 컨테이너 요소에 붙은 제약 조건은 처리하지 않는다. 현재 요청 DTO에는 없다.
- `data`를 필수로 표시한 것은 "컨트롤러가 성공 시 null이 아닌 DTO를 반환한다"는 전제에 따른다. `ApiResponse.success(null)`은 `ApiResponse<Void>`인 로그아웃 API에서만 쓰고 있어, 이 API의 스키마에서는 `data`를 제거한다.
- `servers`(base URL)는 이번 작업에서 지정하지 않았다. springdoc이 요청 주소를 보고 자동으로 채운다.
