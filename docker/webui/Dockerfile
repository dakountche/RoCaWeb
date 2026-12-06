# Multi-stage build of the RoCaWeb web UI (roadmap Phase 5): no committed
# tarball, no local build.sh prerequisite. Build context is the REPO ROOT:
#   docker compose build webui
# (docker/webui/build.sh remains available for local development.)

# 1. Publish commons + learning into a local Maven repository.
FROM maven:3.10.0-eclipse-temurin-27 AS maven
WORKDIR /src
COPY pom.xml ./
COPY commons ./commons
COPY learning ./learning
COPY evaluation ./evaluation
RUN mvn -B -q install -DskipTests

# 2. Stage the Play application with sbt (consumes the local Maven repo).
FROM sbtscala/scala-sbt:eclipse-temurin-25.0.5.1_2_1.13.1_3.3.9 AS sbt
WORKDIR /src/webui
COPY --from=maven /root/.m2 /root/.m2
COPY webui/build.sbt ./
COPY webui/project ./project
RUN sbt -batch update
COPY webui/src ./src
# webui/app is a symlink to the Scala sources in the repo; recreate it here.
RUN ln -s src/main/scala/com/rocaweb/ui app
COPY webui/conf ./conf
COPY webui/public ./public
COPY webui/test ./test
RUN sbt -batch dist

# 3. Runtime.
FROM eclipse-temurin:25-jre
LABEL maintainer="Djibrilla Amadou Kountche <djibrilla.amadoukountche@gmail.com>"
ARG APP_VERSION=1.0.0-SNAPSHOT
RUN apt-get update --yes \
    && apt-get install --yes --no-install-recommends unzip \
    && rm -rf /var/lib/apt/lists/*
COPY --from=sbt /src/webui/target/universal/rocaweb-web-user-interface-${APP_VERSION}.zip /tmp/webui.zip
RUN unzip -q /tmp/webui.zip -d /opt/ && rm /tmp/webui.zip
ENV PATH=/opt/rocaweb-web-user-interface-${APP_VERSION}/bin:$PATH
