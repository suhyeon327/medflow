package com.medflow.common.config;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.medflow.common.exception.ErrorCode;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.converter.ModelConverterContext;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.BooleanSchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.MethodParameter;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.method.HandlerMethod;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.time.LocalTime;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Configuration
public class SwaggerConfig {

    private static final String SCHEMA_REF_PREFIX = "#/components/schemas/";
    private static final String ERROR_RESPONSE_SCHEMA = "ErrorApiResponse";
    private static final String VALIDATION_ERROR_CODE = "VALIDATION_ERROR";
    private static final String EXAMPLE_TIMESTAMP = "2026-12-09T10:00:00";
    // Hibernate Validator 기본 메시지 번들 (메시지를 지정하지 않은 제약 조건이 사용하는 메시지)
    private static final String DEFAULT_VALIDATION_MESSAGES = "org.hibernate.validator.ValidationMessages";
    private static final ParameterNameDiscoverer PARAMETER_NAME_DISCOVERER = new DefaultParameterNameDiscoverer();

    // LocalTime 형식 표시: 기본 Jackson 설정으로 응답은 HH:mm:ss로 직렬화되고, 요청은 HH:mm과 HH:mm:ss를 모두 받음
    static {
        SpringDocUtils.getConfig().replaceWithSchema(LocalTime.class, new StringSchema()
                .pattern("^([01]\\d|2[0-3]):[0-5]\\d(:[0-5]\\d)?$")
                .example("09:00:00")
                .description("시각(HH:mm:ss). 요청 시 HH:mm도 허용"));
    }

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .components(new Components()
                        .addSecuritySchemes("bearer-key",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT"))
                        .addSchemas(ERROR_RESPONSE_SCHEMA, errorApiResponseSchema()))
                .addSecurityItem(new SecurityRequirement().addList("bearer-key"))
                .info(apiInfo());
    }

    // 실패 응답 공통 구조: ApiResponse.fail()은 data가 null이라 @JsonInclude(NON_NULL)로 생략되고 error가 항상 포함됨
    private Schema<?> errorApiResponseSchema() {
        return new ObjectSchema()
                .description("실패 응답 공통 구조")
                .addProperty("success", new BooleanSchema().example(false))
                .addProperty("error", new Schema<>().$ref(SCHEMA_REF_PREFIX + "ErrorResponse"))
                .addProperty("timestamp", new StringSchema().format("date-time"))
                .required(List.of("success", "error", "timestamp"));
    }

    // 실제 예외 처리 코드(GlobalExceptionHandler, Security 핸들러)를 기준으로 API별 오류 응답을 추가
    // - 400: @Valid @RequestBody 검증 실패, 요청 본문 형식 오류, 문자열이 아닌 Path Variable·Query Parameter 타입 불일치
    // - 401: 인증이 필요한 API(공개 API는 @SecurityRequirements()로 보안 요구사항을 비움)
    // - 403: @PreAuthorize가 적용된 API
    // - 그 외: @ApiErrorCodes에 명시한 ErrorCode
    // 같은 상태 코드를 직접 선언한 API는 직접 선언한 내용을 유지함
    @Bean
    public OperationCustomizer errorResponseCustomizer() {
        return (operation, handlerMethod) -> {
            Map<Integer, Map<String, Example>> examplesByStatus = new TreeMap<>();

            addRequestErrors(examplesByStatus, handlerMethod);

            if (requiresAuthentication(operation)) {
                addErrorCode(examplesByStatus, ErrorCode.AUTH_UNAUTHORIZED);
            }
            if (hasPreAuthorize(handlerMethod)) {
                addErrorCode(examplesByStatus, ErrorCode.AUTH_FORBIDDEN);
            }

            ApiErrorCodes apiErrorCodes = handlerMethod.getMethodAnnotation(ApiErrorCodes.class);
            if (apiErrorCodes != null) {
                for (ErrorCode errorCode : apiErrorCodes.value()) {
                    addErrorCode(examplesByStatus, errorCode);
                }
            }

            if (operation.getResponses() == null) {
                operation.setResponses(new ApiResponses());
            }
            examplesByStatus.forEach((status, examples) -> {
                String statusCode = String.valueOf(status);
                if (operation.getResponses().containsKey(statusCode)) {
                    return;
                }
                operation.getResponses().addApiResponse(statusCode, errorApiResponse(examples));
            });
            return operation;
        };
    }

    // 요청값 관련 400 오류: GlobalExceptionHandler가 모두 VALIDATION_ERROR 코드로 응답
    private void addRequestErrors(Map<Integer, Map<String, Example>> examplesByStatus, HandlerMethod handlerMethod) {
        for (MethodParameter parameter : handlerMethod.getMethodParameters()) {
            parameter.initParameterNameDiscovery(PARAMETER_NAME_DISCOVERER);

            if (parameter.hasParameterAnnotation(RequestBody.class)) {
                if (parameter.hasParameterAnnotation(Valid.class)) {
                    // MethodArgumentNotValidException: 검증에 실패한 필드 중 하나의 메시지를 반환
                    addExample(examplesByStatus, 400, VALIDATION_ERROR_CODE,
                            "요청값 검증 실패 (검증에 실패한 필드 중 하나의 메시지)",
                            VALIDATION_ERROR_CODE, validationMessage(parameter.getParameterType()));
                }
                // HttpMessageNotReadableException: 본문 누락, JSON 형식 오류, Enum·날짜 값 변환 실패
                addExample(examplesByStatus, 400, "INVALID_BODY",
                        "요청 본문 누락 또는 JSON 형식·값 변환 오류",
                        VALIDATION_ERROR_CODE, "요청 본문 형식이 올바르지 않습니다.");
                continue;
            }

            // MethodArgumentTypeMismatchException: 문자열이 아닌 파라미터의 타입 변환 실패
            String name = typedRequestParameterName(parameter);
            if (name != null) {
                addExample(examplesByStatus, 400, "INVALID_PARAMETER_" + name,
                        name + " 값의 타입이 올바르지 않음",
                        VALIDATION_ERROR_CODE, "Invalid request parameter: " + name);
            }
        }
    }

    // @PathVariable, @RequestParam 중 문자열이 아닌 파라미터의 이름 (타입 불일치 오류가 발생할 수 있음)
    private String typedRequestParameterName(MethodParameter parameter) {
        if (parameter.getParameterType() == String.class) {
            return null;
        }
        PathVariable pathVariable = parameter.getParameterAnnotation(PathVariable.class);
        if (pathVariable != null) {
            return !pathVariable.name().isEmpty() ? pathVariable.name() : parameter.getParameterName();
        }
        RequestParam requestParam = parameter.getParameterAnnotation(RequestParam.class);
        if (requestParam != null) {
            return !requestParam.name().isEmpty() ? requestParam.name() : parameter.getParameterName();
        }
        return null;
    }

    // 첫 번째 필수(@NotNull·@NotBlank) 필드의 검증 메시지를 예시로 사용
    // 메시지를 지정하지 않은 경우 Bean Validation 기본 메시지(한국어)를 사용하며, 실제 메시지는 요청 Locale에 따라 달라짐
    private String validationMessage(Class<?> requestType) {
        for (Field field : requestType.getDeclaredFields()) {
            for (Class<? extends Annotation> required : List.of(NotNull.class, NotBlank.class)) {
                Annotation annotation = field.getAnnotation(required);
                if (annotation == null) {
                    continue;
                }
                String message = (String) AnnotationUtils.getValue(annotation, "message");
                return resolveDefaultMessage(message);
            }
        }
        return "요청값이 올바르지 않습니다.";
    }

    private String resolveDefaultMessage(String message) {
        if (message == null || !message.startsWith("{") || !message.endsWith("}")) {
            return message;
        }
        String key = message.substring(1, message.length() - 1);
        try {
            return ResourceBundle.getBundle(DEFAULT_VALIDATION_MESSAGES, Locale.KOREAN).getString(key);
        } catch (MissingResourceException e) {
            return message;
        }
    }

    // 전역 보안 요구사항이 적용되는 경우(operation에 별도 지정 없음) 또는 보안 요구사항이 지정된 경우 인증 필요
    private boolean requiresAuthentication(Operation operation) {
        return operation.getSecurity() == null || !operation.getSecurity().isEmpty();
    }

    private boolean hasPreAuthorize(HandlerMethod handlerMethod) {
        return handlerMethod.hasMethodAnnotation(PreAuthorize.class)
                || AnnotatedElementUtils.hasAnnotation(handlerMethod.getBeanType(), PreAuthorize.class);
    }

    private void addErrorCode(Map<Integer, Map<String, Example>> examplesByStatus, ErrorCode errorCode) {
        addExample(examplesByStatus, errorCode.getStatus().value(), errorCode.getCode(),
                errorCode.getMessage(), errorCode.getCode(), errorCode.getMessage());
    }

    private void addExample(
            Map<Integer, Map<String, Example>> examplesByStatus,
            int status,
            String name,
            String summary,
            String code,
            String message
    ) {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("code", code);
        error.put("message", message);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("error", error);
        body.put("timestamp", EXAMPLE_TIMESTAMP);

        examplesByStatus
                .computeIfAbsent(status, key -> new LinkedHashMap<>())
                .putIfAbsent(name, new Example().summary(summary).value(body));
    }

    // 오류 코드 목록을 설명으로 표시하고, 응답 본문은 실패 응답 공통 구조를 참조
    private io.swagger.v3.oas.models.responses.ApiResponse errorApiResponse(Map<String, Example> examples) {
        String codes = examples.values().stream()
                .map(example -> (String) ((Map<?, ?>) ((Map<?, ?>) example.getValue()).get("error")).get("code"))
                .distinct()
                .collect(Collectors.joining(", "));

        MediaType mediaType = new MediaType()
                .schema(new Schema<>().$ref(SCHEMA_REF_PREFIX + ERROR_RESPONSE_SCHEMA))
                .examples(examples);

        return new io.swagger.v3.oas.models.responses.ApiResponse()
                .description("오류 코드: " + codes)
                .content(new Content().addMediaType(org.springframework.http.MediaType.APPLICATION_JSON_VALUE, mediaType));
    }

    // @NotBlank 필드를 문서에 반영: @Size(max)를 함께 쓰면 minLength가 0으로 생성되므로
    // 모델 스키마가 완성된 뒤 minLength 1, 공백이 아닌 문자 1개 이상(pattern)으로 보정
    @Bean
    public ModelConverter notBlankModelConverter() {
        return new ModelConverter() {
            @Override
            public Schema resolve(AnnotatedType type, ModelConverterContext context, Iterator<ModelConverter> chain) {
                if (!chain.hasNext()) {
                    return null;
                }
                Schema resolved = chain.next().resolve(type, context, chain);
                // 다른 DTO 안에 중첩된 DTO도 속성으로 해석되므로 속성 여부와 관계없이 보정
                if (resolved == null) {
                    return null;
                }
                Schema<?> model = findModel(resolved, context);
                applyNotBlank(model, Json.mapper().constructType(type.getType()).getRawClass());
                applyNullableEnum(model);
                return resolved;
            }
        };
    }

    // 참조($ref)로 반환된 경우 등록된 모델 스키마를 찾음
    private Schema<?> findModel(Schema<?> resolved, ModelConverterContext context) {
        String ref = resolved.get$ref();
        if (ref == null) {
            return resolved;
        }
        Map<String, Schema> definedModels = context.getDefinedModels();
        return ref.startsWith(SCHEMA_REF_PREFIX)
                ? definedModels.get(ref.substring(SCHEMA_REF_PREFIX.length()))
                : null;
    }

    // types에 null을 넣은 enum 필드는 enum 목록에도 null이 있어야 null 값이 유효하므로 목록에 null을 추가
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void applyNullableEnum(Schema<?> model) {
        if (model == null || model.getProperties() == null) {
            return;
        }
        for (Schema property : model.getProperties().values()) {
            if (property.getTypes() != null
                    && property.getTypes().contains("null")
                    && property.getEnum() != null
                    && !property.getEnum().contains(null)) {
                property.getEnum().add(null);
            }
        }
    }

    private void applyNotBlank(Schema<?> model, Class<?> modelClass) {
        if (model == null || model.getProperties() == null) {
            return;
        }
        for (Class<?> current = modelClass; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (!field.isAnnotationPresent(NotBlank.class)) {
                    continue;
                }
                Schema<?> property = model.getProperties().get(propertyName(field));
                if (property == null) {
                    continue;
                }
                if (property.getMinLength() == null || property.getMinLength() < 1) {
                    property.setMinLength(1);
                }
                if (property.getPattern() == null) {
                    property.setPattern("\\S");
                }
            }
        }
    }

    // @JsonProperty로 이름을 바꾼 필드는 JSON 속성명을 사용
    private String propertyName(Field field) {
        JsonProperty jsonProperty = field.getAnnotation(JsonProperty.class);
        return jsonProperty != null && !jsonProperty.value().isEmpty() ? jsonProperty.value() : field.getName();
    }

    private Info apiInfo() {
        return new Info()
                .title("Medflow API")
                .description("병원 예약 및 문진 플랫폼 API 문서")
                .version("1.0.0");
    }
}
