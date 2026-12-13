package tech.pedronhamirre.fileapi.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ApiVersionConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Native API versioning (Spring Framework 7).
 * <p>
 * The version is read from the second path segment ({@code /api/v1/...}, the leading {@code v} is ignored) and
 * matched against the {@code version} attribute of the request mappings. Requests for a version that no controller
 * declares, e.g. {@code /api/v9/files}, are rejected with 400.
 * <p>
 * Only paths under {@code /api/} are versioned, so Swagger UI ({@code /swagger-ui.html}, {@code /v3/api-docs})
 * and Actuator ({@code /actuator/**}) keep working.
 */
@Configuration(proxyBeanMethods = false)
public class ApiVersioningConfig implements WebMvcConfigurer {

    @Override
    public void configureApiVersioning(ApiVersionConfigurer configurer) {
        configurer.usePathSegment(1, path -> path.pathWithinApplication().value().startsWith("/api/"));
    }
}
