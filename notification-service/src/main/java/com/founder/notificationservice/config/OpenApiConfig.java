package com.founder.notificationservice.config;

import com.founder.notificationservice.exception.handler.BusinessErrorCodes;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenApiCustomizer serverCustomizer() {
        return openApi -> openApi.setServers(List.of(
                new Server().url("/api/v1").description("Gateway")
        ));
    }

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .addSecurityItem(new SecurityRequirement().addList("Bearer Auth"))
                .components(new Components()
                        .addSecuritySchemes("Bearer Auth",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                                        .in(SecurityScheme.In.HEADER)
                                        .name("Authorization")));
    }

    @Bean
    public OpenApiCustomizer errorResponseCustomizer() {
        return openApi -> {
            Components components = openApi.getComponents();
            addBusinessErrorCatalog(components);
            components.addSchemas("ExceptionResponse", exceptionResponseSchema());
            components.addResponses("BusinessError", new ApiResponse()
                    .description("Business error response. See BusinessErrorCodeCatalog for codes and static messages.")
                    .content(new Content().addMediaType("application/json", new MediaType()
                            .schema(new Schema<>().$ref("#/components/schemas/ExceptionResponse")))));

            if (openApi.getPaths() == null) {
                return;
            }

            for (PathItem pathItem : openApi.getPaths().values()) {
                for (Operation operation : pathItem.readOperations()) {
                    if (operation.getResponses() == null) {
                        operation.setResponses(new ApiResponses());
                    }
                    if (!operation.getResponses().containsKey("default")) {
                        operation.getResponses().addApiResponse("default", new ApiResponse()
                                .$ref("#/components/responses/BusinessError"));
                    }
                }
            }
        };
    }

    private Schema<?> exceptionResponseSchema() {
        return new Schema<>()
                .type("object")
                .addProperty("timestamp", new Schema<>().type("string").format("date-time"))
                .addProperty("status", new Schema<>().type("integer").format("int32"))
                .addProperty("code", new Schema<>().$ref("#/components/schemas/BusinessErrorCode"))
                .addProperty("businessErrorCode", new Schema<>().$ref("#/components/schemas/BusinessErrorNumericCode"))
                .addProperty("message", new Schema<>().type("string"))
                .addProperty("path", new Schema<>().type("string"))
                .addProperty("validationErrors", new Schema<>().type("object")
                        .additionalProperties(new ArraySchema().items(new Schema<>().type("string"))));
    }

    private void addBusinessErrorCatalog(Components components) {
        List<String> codes = new ArrayList<>();
        List<Integer> numericCodes = new ArrayList<>();
        List<Map<String, Object>> catalog = new ArrayList<>();

        for (BusinessErrorCodes errorCode : BusinessErrorCodes.values()) {
            codes.add(errorCode.name());
            numericCodes.add(errorCode.getCode());

            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("code", errorCode.name());
            entry.put("businessErrorCode", errorCode.getCode());
            entry.put("httpStatus", errorCode.getHttpStatus().value());
            entry.put("message", errorCode.getMessage());
            catalog.add(entry);
        }

        components.addSchemas("BusinessErrorCode", new Schema<String>()
                .type("string")
                .description("Stable localization key returned in the code field.")
                ._enum(codes));
        components.addSchemas("BusinessErrorNumericCode", new Schema<Integer>()
                .type("integer")
                .format("int32")
                .description("Service-specific numeric code returned in the businessErrorCode field.")
                ._enum(numericCodes));
        components.addSchemas("BusinessErrorCodeEntry", new Schema<>()
                .type("object")
                .addProperty("code", new Schema<>().$ref("#/components/schemas/BusinessErrorCode"))
                .addProperty("businessErrorCode", new Schema<>().$ref("#/components/schemas/BusinessErrorNumericCode"))
                .addProperty("httpStatus", new Schema<>().type("integer").format("int32"))
                .addProperty("message", new Schema<>().type("string")));
        components.addSchemas("BusinessErrorCodeCatalog", new ArraySchema()
                .description("All business error codes exposed by this service with their static messages.")
                .items(new Schema<>().$ref("#/components/schemas/BusinessErrorCodeEntry"))
                .example(catalog));
    }
}
