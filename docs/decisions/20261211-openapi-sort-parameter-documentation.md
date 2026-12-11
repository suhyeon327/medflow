# 페이지 조회 API의 sort 파라미터를 실제 정렬 처리 방식대로 문서화하는 방식 선택

# 1. 배경 및 문제 상황

- 페이지 조회 API 7개는 모두 `@ParameterObject Pageable`을 받아 OpenAPI에 같은 `sort` 파라미터 설명(springdoc 기본 영문 설명)이 생성되었다.
- 실제 정렬 처리는 Repository 구현에 따라 세 가지로 달랐다.
  - Spring Data JPA 쿼리에 Pageable을 그대로 넘기는 API(관리자 회원·의사·병원 목록, 공개 병원 목록): 존재하지 않는 속성이면 `GlobalExceptionHandler`가 400(`VALIDATION_ERROR`, `Invalid request parameter: sort`)으로 응답
  - QueryDSL에서 허용 속성만 골라 쓰는 API(관리자·의사 예약 목록): 지원하지 않는 속성은 무시하고 기본 정렬로 대체
  - 정렬 조건을 쓰지 않는 API(환자 예약 목록): `period`에 따라 고정 정렬
- 그 결과 실측(`GET /api/v1/hospitals?sort=foo` → 400)과 달리 `GET /api/v1/hospitals`, `GET /api/v1/admin/hospitals` 명세에는 400 응답이 없었고, 환자 예약 목록은 적용되지 않는 `sort`를 받는 것처럼 문서화되어 있었다.
- 제약 조건: API 동작과 URL·파라미터는 바꾸지 않는다. 오류 응답은 기존 `SwaggerConfig`의 `OperationCustomizer`가 코드 구조를 보고 자동으로 추가하는 구조를 유지한다.

# 2. 고려한 대안

| 대안 | 장점 | 단점 |
| --- | --- | --- |
| Pageable이 있으면 모든 API에 sort 400을 자동 추가 | 추가 코드가 가장 적음 | QueryDSL 예약 목록 3개는 실제로 400이 나지 않으므로 사실과 다른 오류가 문서화됨 |
| 각 메서드에 springdoc `@Parameter(name = "sort", ...)`와 `@ApiResponse(responseCode = "400")`를 직접 선언 | 새 클래스가 필요 없음 | 직접 선언한 400이 자동 생성되는 타입 불일치·검증 오류 예시를 덮어써 기존 400 문서가 사라짐. `@ParameterObject` 필드와의 병합 동작은 확인 필요 |
| 정렬 처리 방식을 선언하는 `@ApiSort` 어노테이션을 두고 `OperationCustomizer`가 설명과 400 예시를 반영 | 기존 `@ApiErrorCodes`와 같은 방식이라 자동 생성 400 예시와 합쳐짐. API별 실제 처리 방식을 명시적으로 남김 | 어노테이션 1개 추가. 정렬 구현을 바꾸면 어노테이션도 함께 고쳐야 함 |

# 3. **최종 결정 및 선택 이유**

#### 결정

`common/openapi/ApiSort` 어노테이션(`description`, `rejectsUnknownProperty`)을 추가하고, `SwaggerConfig`의 오류 응답 커스터마이저가 `sort` 파라미터 설명을 바꾸고 `rejectsUnknownProperty = true`인 API에만 400 `INVALID_PARAMETER_sort` 예시를 추가하도록 했다.

#### **선택 이유**

- 정렬 처리 방식은 Controller 시그니처가 아니라 Repository 구현에 달려 있어 코드 구조만으로 자동 판별할 수 없으므로 API별로 명시해야 한다.
- 이미 `@ApiErrorCodes`로 "실제 발생하는 오류를 메서드에 선언하고 커스터마이저가 합친다"는 방식을 쓰고 있어, 같은 방식을 따르면 자동 생성되는 400 예시(타입 불일치 등)를 덮어쓰지 않는다.
- 실제로 400이 나지 않는 QueryDSL 예약 목록에는 400을 추가하지 않아 "실제 코드와 다른 내용을 추가하지 않는다"는 원칙을 지킬 수 있다.

# 4. 적용 결과 및 한계

#### **적용 결과**

- 적용 API: `AdminUserController.getUsers`, `AdminHospitalController.getHospitals`, `AdminDoctorController.getDoctors`, `HospitalController.getHospitals`(이상 `rejectsUnknownProperty = true`), `AdminReservationController.searchReservations`, `DoctorReservationController.getDoctorReservations`, `ReservationController.getPatientReservations`(이상 `false`)
- `/v3/api-docs` 비교(수정 전 8080 실행 서버, 수정 후 8081에서 수정한 소스로 실행): `GET /api/v1/hospitals`, `GET /api/v1/admin/hospitals`에 400 응답 추가, 7개 API의 `sort` 설명이 실제 정렬 방식으로 변경
- 실측: 수정 후 서버에서 `GET /api/v1/hospitals?sort=foo` → 400 `Invalid request parameter: sort` (명세와 일치)
- 관련 파일: `backend/src/main/java/com/medflow/common/openapi/ApiSort.java`, `backend/src/main/java/com/medflow/common/config/SwaggerConfig.java`

측정 환경

* 실행 환경: 확인 필요 (성능 측정 없음)
* DB: 확인 필요 (성능 측정 없음)
* 데이터 규모: 확인 필요 (성능 측정 없음)
* 측정 도구: 확인 필요 (성능 측정 없음)
* 측정 조건: 확인 필요 (성능 측정 없음)
* 측정 지표: 확인 필요 (성능 측정 없음)

#### **한계 및 후속 고려 사항**

- 정렬 구현(Repository)을 바꾸면 `@ApiSort` 설명도 직접 고쳐야 하며, 이를 검증하는 테스트는 없다.
- 관리자 회원·의사·병원 목록의 400(정렬)은 관리자 토큰이 필요해 이번에 실제 호출로는 확인하지 않았다. 같은 Spring Data 메서드 쿼리 경로의 처리는 기존 `AdminUserControllerTest`에서 검증되어 있다(확인 필요: 의사·병원 목록은 별도 테스트 없음).
