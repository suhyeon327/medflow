package com.medflow.common.config;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.converter.ModelConverterContext;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import jakarta.validation.constraints.NotBlank;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.lang.reflect.Field;
import java.util.Iterator;
import java.util.Map;

@Configuration
public class SwaggerConfig {

    private static final String SCHEMA_REF_PREFIX = "#/components/schemas/";

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .components(new Components()
                        .addSecuritySchemes("bearer-key",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearer-key"))
                .info(apiInfo());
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
                applyNotBlank(findModel(resolved, context), Json.mapper().constructType(type.getType()).getRawClass());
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
