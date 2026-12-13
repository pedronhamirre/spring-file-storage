package tech.pedronhamirre.fileapi;

import org.springframework.boot.SpringApplication;

/**
 * Runs the service locally with a PostgreSQL started by Testcontainers, no docker-compose needed:
 * {@code ./mvnw spring-boot:test-run}.
 */
public class TestFileApiApplication {

    public static void main(String[] args) {
        SpringApplication.from(FileApiApplication::main)
                .with(TestcontainersConfiguration.class)
                .run(args);
    }
}
