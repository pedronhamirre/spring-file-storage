package tech.pedronhamirre.fileapi.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.nio.file.Path;

/**
 * Settings under the {@code file.*} prefix in {@code application.properties}.
 *
 * @param uploadDir directory where uploaded files are written; {@code uploads} when not configured, so it is never
 *                  {@code null}
 */
@ConfigurationProperties("file")
public record FileStorageProperties(@DefaultValue("uploads") Path uploadDir) {
}
