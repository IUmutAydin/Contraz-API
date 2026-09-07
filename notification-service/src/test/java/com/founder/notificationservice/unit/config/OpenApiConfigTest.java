package com.founder.notificationservice.unit.config;

import com.founder.notificationservice.config.OpenApiConfig;
import com.founder.notificationservice.exception.handler.BusinessErrorCodes;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OpenApiConfigTest {

    @Test
    void errorResponseCustomizer_publishesBusinessErrorCatalog() {
        OpenApiConfig config = new OpenApiConfig();
        OpenAPI openAPI = config.customOpenAPI();
        openAPI.setPaths(new Paths().addPathItem("/test", new PathItem().get(
                new Operation().responses(new ApiResponses()
                        .addApiResponse("200", new ApiResponse().description("OK"))))));

        config.errorResponseCustomizer().customise(openAPI);

        Components components = openAPI.getComponents();
        assertThat(components.getSchemas()).containsKeys(
                "ExceptionResponse", "BusinessErrorCode", "BusinessErrorNumericCode",
                "BusinessErrorCodeEntry", "BusinessErrorCodeCatalog");
        assertThat(components.getSchemas().get("BusinessErrorCode").getEnum())
                .contains(BusinessErrorCodes.NOTIFICATION_NOT_FOUND.name());
        assertThat(components.getSchemas().get("BusinessErrorCodeCatalog").getExample()).isNotNull();
        assertThat(components.getSchemas().get("ExceptionResponse").getProperties())
                .containsKeys("code", "businessErrorCode", "message");
        assertThat(openAPI.getPaths().get("/test").getGet().getResponses())
                .containsKey("default");
    }
}
