# 테스트 프로필에서도 실제 Gemini API가 호출되어 문진 동시성 테스트가 간헐적으로 시간 초과

#### 1. 문제

* `./gradlew test` 전체 실행 시 373개 중 `QuestionnaireConcurrencyIntegrationTest` 1개가 실패했다.

  ```
  org.awaitility.core.ConditionTimeoutException: Condition with Lambda expression in
  com.medflow.questionnaire.service.QuestionnaireConcurrencyIntegrationTest was not fulfilled within 10 seconds.
      at ...QuestionnaireConcurrencyIntegrationTest.tearDown(QuestionnaireConcurrencyIntegrationTest.java:108)
  ```

* 테스트의 검증 자체는 통과했다. 실패 지점은 tearDown이다. tearDown은 비동기 AI 분석이 끝날 때까지(상태가 `PENDING`·`PROCESSING`이 아닐 때까지) 최대 10초를 기다리는데, 이 시간을 넘겼다.
* 재현 조건이 일정하지 않았다.
  * 단독 실행: 한 번 통과
  * `BackendApplicationTests`와 함께 실행: 기존 코드만으로도 실패
  * 같은 조합을 다시 실행: 실패
* 로그에는 `gemini analysis start` 다음에 `gemini analysis completed`가 남지 않았다.

#### 2. 원인

* 사용자 환경 변수 `AI_PROVIDER=gemini`가 `application-test.yml`의 `ai.provider: fake`를 덮어써서, 테스트에서도 `GeminiQuestionnaireAnalyzer`가 선택되었다.
  * Spring Boot 외부 설정 우선순위에서 OS 환경 변수는 프로필별 설정 파일(`application-test.yml`)보다 높다. 그리고 relaxed binding으로 `AI_PROVIDER`가 `ai.provider`에 바인딩된다.
  * 이 환경 변수는 사용자 범위로 등록되어 있다(`[Environment]::GetEnvironmentVariable('AI_PROVIDER','User')` → `gemini`). `medflow-env.bat`에도 `set "AI_PROVIDER=gemini"`가 있다.
* 그 결과 테스트가 실제 Gemini API를 네트워크로 호출했다. 응답이 10초 안에 오면 통과하고 늦으면 실패했다. 실행할 때마다 결과가 달랐던 이유다.
* 확인 방법: 테스트 실행 중 `jstack`으로 3초마다 스레드 덤프를 떴다. `questionnaire-analysis-1` 스레드가 실제 Gemini 호출 응답을 기다리고 있었다.

  ```
  "questionnaire-analysis-1" ... elapsed=11.01s ... in Object.wait()
     java.lang.Thread.State: WAITING (on object monitor)
      at okhttp3.internal.http2.Http2Stream.takeHeaders(Http2Stream.kt:140)
      at com.medflow.questionnaire.analysis.GeminiQuestionnaireAnalyzer.analyze(GeminiQuestionnaireAnalyzer.java:53)
  ```

  31초 시점에는 응답을 받고 `completeAnalysis()`를 실행 중이었다. 멈춘 것이 아니라 느린 외부 호출을 기다린 것이다.
* 처음에는 Spring 컨텍스트가 하나 더 생겨서 생긴 문제로 의심했다. 그러나 컨텍스트를 공유하도록 바꾼 뒤에도, 그리고 변경을 모두 뺀 기존 코드에서도 실패해서 원인에서 제외했다.

#### 3. 해결 및 판단

* Gradle `test` 작업에 시스템 프로퍼티 `ai.provider=fake`를 지정했다. Java 시스템 프로퍼티는 OS 환경 변수보다 우선순위가 높다.
* 검토한 방법

  | 방법 | 판단 |
  | --- | --- |
  | `application-test.yml` 값 변경 | 환경 변수보다 우선순위가 낮아 효과 없음 |
  | 각 `@SpringBootTest`에 `properties = "ai.provider=fake"` 추가 | 효과는 있지만 7개 클래스를 고쳐야 함. 새 테스트에서 누락하기 쉬움 |
  | 사용자 환경 변수 제거 | 로컬 실행(`medflow-env.bat`, Docker)에 필요한 값이라 제거할 수 없음. 다른 개발 환경에서 다시 발생함 |
  | Gradle `test` 작업에 시스템 프로퍼티 지정 | 한 곳만 고치면 되고, 실행 환경과 관계없이 모든 테스트에 적용됨 → 선택 |

* Gradle을 거치지 않는 IDE 테스트 실행기(예: IntelliJ의 "Run tests using: IntelliJ IDEA")에는 적용되지 않는다. 확인이 필요하다.

#### 4. 검증

* `BackendApplicationTests` + `QuestionnaireConcurrencyIntegrationTest` 조합: 수정 전 실패 → 수정 후 통과 (`BUILD SUCCESSFUL`)
* 수정 후 로그에서 Fake 분석기가 사용된 것을 확인했다.

  ```
  gemini analysis completed: questionnaireId=1, duration=3ms
  ```

  (로그 문구의 "gemini"는 분석기 종류와 관계없이 출력되는 고정 문구다.)
* 전체 테스트(`./gradlew test`): 373개 모두 통과 (`BUILD SUCCESSFUL`). 수정 전에는 373개 중 1개 실패

측정 환경

* 실행 환경: 로컬 Windows 11, CPU·메모리 확인 필요
* DB: MySQL 8.4 (Docker 컨테이너 `medflow-mysql`, 로컬)
* 데이터 규모: 테스트마다 생성하는 데이터만 사용
* 측정 도구: 테스트 로그(`QuestionnaireAnalysisService`의 duration 로그), `jstack`
* 측정 조건: 같은 예약에 문진 작성 요청 10건 동시 실행, 1회 측정
* 측정 지표: AI 분석 소요 시간 (수정 전 1회 관측: 10초 초과 / 수정 후: 3ms)

#### 5. 결과

* 테스트가 외부 Gemini API에 의존하지 않게 되어, 네트워크 상태에 따라 결과가 달라지지 않는다.
* 테스트 실행 중 실제 API 키로 외부 호출이 발생하던 문제도 함께 사라졌다.

관련 코드

* `backend/build.gradle`

  ```groovy
  tasks.named('test') {
  	useJUnitPlatform()
  	// OS 환경 변수(AI_PROVIDER)는 application-test.yml보다 우선하므로, 실행 환경과 관계없이 테스트가 실제 AI API를 호출하지 않도록
  	// 환경 변수보다 우선하는 시스템 프로퍼티로 Fake 분석기를 지정
  	systemProperty 'ai.provider', 'fake'
  }
  ```

* `backend/src/test/resources/application-test.yml`: `ai.provider: fake` (환경 변수에 덮어써지던 설정)
* `backend/src/main/java/com/medflow/questionnaire/analysis/GeminiQuestionnaireAnalyzer.java`: `@ConditionalOnProperty(name = "ai.provider", havingValue = "gemini")`
