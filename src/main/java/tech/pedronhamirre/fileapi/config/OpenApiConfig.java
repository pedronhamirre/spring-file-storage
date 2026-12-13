package tech.pedronhamirre.fileapi.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Metadata shown in the generated OpenAPI document ({@code /v3/api-docs}) and in Swagger UI ({@code /swagger-ui.html}).
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    @Bean
    OpenAPI fileApiOpenApi() {
        return new OpenAPI().info(new Info()
                .title("File Storage Service")
                .version("v1")
                .description("Microservice to upload, list, download and delete files. Learning project."));
    }
}
