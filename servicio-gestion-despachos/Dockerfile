# syntax=docker/dockerfile:1

FROM maven:3-eclipse-temurin-21 AS compilacion
WORKDIR /compilacion

COPY pom.xml ./
COPY src/ src/
# Usa Maven preinstalado y el mirror oficial de Google para Maven Central para evitar
# cortes de wget en mvnw y limites 429 de repo.maven.apache.org en GitHub Actions/Render.
# La imagen final (ejecucion) sigue siendo eclipse-temurin:21-jre-jammy y solo copia el JAR.
RUN printf '%s\n' \
    '<settings><mirrors><mirror>' \
    '<id>google-maven-central</id>' \
    '<mirrorOf>central</mirrorOf>' \
    '<url>https://maven-central.storage-download.googleapis.com/maven2</url>' \
    '</mirror></mirrors></settings>' > /tmp/maven-settings.xml
RUN --mount=type=cache,target=/root/.m2 \
    mvn -s /tmp/maven-settings.xml --batch-mode --no-transfer-progress -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre-jammy AS ejecucion
WORKDIR /app

RUN apt-get update \
    && DEBIAN_FRONTEND=noninteractive apt-get upgrade -y \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --gid 10001 despacho \
    && useradd --uid 10001 --gid despacho --no-create-home --shell /usr/sbin/nologin despacho

COPY --from=compilacion --chown=10001:10001 /compilacion/target/servicio-gestion-despachos-*.jar /app/aplicacion.jar

ENV PORT=8081
USER 10001:10001
EXPOSE 8081

HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 \
    CMD curl --fail --silent --max-time 4 "http://127.0.0.1:${PORT}/actuator/health" > /dev/null || exit 1

ENTRYPOINT ["java", "-jar", "/app/aplicacion.jar"]
