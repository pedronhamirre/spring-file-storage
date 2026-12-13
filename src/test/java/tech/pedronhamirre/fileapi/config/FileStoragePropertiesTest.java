package tech.pedronhamirre.fileapi.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FileStoragePropertiesTest {

    @Test
    void uploadDirDefaultsToUploadsWhenNotConfigured() {
        Binder binder = new Binder(new MapConfigurationPropertySource());

        FileStorageProperties properties = binder.bindOrCreate("file", FileStorageProperties.class);

        assertThat(properties.uploadDir()).isEqualTo(Path.of("uploads"));
    }

    @Test
    void uploadDirCanBeConfigured() {
        Binder binder = new Binder(new MapConfigurationPropertySource(Map.of("file.upload-dir", "/data/uploads")));

        FileStorageProperties properties = binder.bindOrCreate("file", FileStorageProperties.class);

        assertThat(properties.uploadDir()).isEqualTo(Path.of("/data/uploads"));
    }
}
