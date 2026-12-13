# syntax=docker/dockerfile:1

# ---- Build: compile and package the application ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /build

# Download dependencies in their own layer, so they are cached until pom.xml changes.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q dependency:go-offline

COPY src ./src
# Tests need Docker (Testcontainers) and run in CI, not inside the image build.
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q package -DskipTests \
    && cp target/file-api-*.jar application.jar \
    && java -Djarmode=tools -jar application.jar extract --layers --destination extracted

# ---- Runtime: JRE only, non-root user, layered jar ----
FROM eclipse-temurin:25-jre
RUN groupadd --system app && useradd --system --gid app --no-create-home app \
    && mkdir -p /data/uploads && chown app:app /data/uploads
WORKDIR /app

# Least to most frequently changed, to make the most of Docker's layer cache.
COPY --from=build /build/extracted/dependencies/ ./
COPY --from=build /build/extracted/spring-boot-loader/ ./
COPY --from=build /build/extracted/snapshot-dependencies/ ./
COPY --from=build /build/extracted/application/ ./

ENV FILE_UPLOAD_DIR=/data/uploads
VOLUME /data/uploads
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "application.jar"]
