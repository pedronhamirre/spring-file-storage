package tech.pedronhamirre.fileapi.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

/**
 * Settings under the {@code file.*} prefix in {@code application.properties}.
 *
 * @param uploadDir directory where uploaded files are written
 */
@ConfigurationProperties("file")
public record FileStorageProperties(Path uploadDir) {
}
