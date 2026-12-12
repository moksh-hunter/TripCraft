# syntax=docker/dockerfile:1
ARG PACKAGE_STAGE=build
FROM eclipse-temurin:21-jdk-noble@sha256:43151467884a80872f6b3683c08969a8d07188ce3d0c357da52bb7e931c350c1 AS build
WORKDIR /workspace
COPY .mvn/ .mvn/
COPY --chmod=755 mvnw .
COPY pom.xml .
COPY src/ src/
ARG SOURCE_DATE_EPOCH=1796947200
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -ntp -DskipTests "-Dproject.build.outputTimestamp=${SOURCE_DATE_EPOCH}" clean package

FROM scratch AS verified-package
COPY target/tripcraft-0.1.0-SNAPSHOT.jar /workspace/target/tripcraft-0.1.0-SNAPSHOT.jar

FROM ${PACKAGE_STAGE} AS package

FROM eclipse-temurin:21-jre-noble@sha256:d8c4be3c3bfbb003cf84ce7ad32dd73533cee8f21bd8a0a1f9a38eaddcdfd443
WORKDIR /opt/tripcraft
COPY --from=package --chown=10001:10001 /workspace/target/tripcraft-0.1.0-SNAPSHOT.jar app.jar
USER 10001:10001
EXPOSE 8080
STOPSIGNAL SIGTERM
HEALTHCHECK --interval=15s --timeout=4s --start-period=60s --retries=4 \
    CMD ["bash", "-ec", "exec 3<>/dev/tcp/127.0.0.1/${PORT:-8080}; printf 'GET /actuator/health HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n' >&3; IFS= read -r response <&3; [[ \"$response\" == 'HTTP/1.1 200 '* ]]"]
ENTRYPOINT ["java", "-jar", "/opt/tripcraft/app.jar"]
