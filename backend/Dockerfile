# syntax=docker/dockerfile:1
# Multi-stage build. Pins JDK 21 explicitly in both stages so the container build is
# reproducible regardless of the host machine's JAVA_HOME/PATH (see backend/README.md).

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
# The image's own JDK is already 21, but pom.xml's maven-toolchains-plugin still requires a
# registered toolchain (same requirement as local dev - see backend/README.md) - register the
# image's own JDK as that toolchain. Written outside /root/.m2 (not the default
# ~/.m2/toolchains.xml location) because /root/.m2 is a BuildKit cache mount below, which
# would otherwise shadow it; -t points Maven at it explicitly instead.
RUN printf '<toolchains><toolchain><type>jdk</type><provides><version>21</version></provides><configuration><jdkHome>%s</jdkHome></configuration></toolchain></toolchains>' "$JAVA_HOME" > /root/toolchains.xml
# The BuildKit cache mount on /root/.m2 persists downloaded artifacts across build attempts
# (even failed ones) and across rebuilds unrelated to pom.xml changes - this Maven Central
# network path has shown transient truncated-download failures on large artifacts, so letting
# retries resume from a warm cache rather than re-downloading everything matters here.
# -Dmaven.test.skip=true (not just -DskipTests) also skips compiling tests, so heavy
# test-only deps (Testcontainers et al.) are never pulled into a production image build.
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 \
    mvn -q -B -t /root/toolchains.xml -Dmaven.test.skip=true dependency:go-offline dependency:resolve-plugins
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    mvn -q -B -t /root/toolchains.xml -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre
RUN useradd --create-home --shell /usr/sbin/nologin appuser
WORKDIR /app
COPY --from=build /build/target/sales-backend-*.jar app.jar
RUN chown appuser:appuser app.jar
USER appuser
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=5s --retries=10 --start-period=30s \
  CMD wget -qO- http://localhost:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
