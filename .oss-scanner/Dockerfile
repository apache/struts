# Build image for Anthropic's OSS Scanner (https://github.com/anthropics/oss-scanner).
# The scan runs without network access, so everything Maven needs is fetched here.
FROM eclipse-temurin:17-jdk-noble
ENV DEBIAN_FRONTEND=noninteractive \
    LANG=C.UTF-8 \
    LC_ALL=C.UTF-8 \
    USER=root \
    MAVEN_ARGS="--batch-mode --no-transfer-progress"
RUN apt-get update && apt-get install -y --no-install-recommends git unzip \
    && rm -rf /var/lib/apt/lists/*

COPY . /src
WORKDIR /src

# Running the tests here, not only compiling, caches Surefire's providers and every test dependency.
RUN ./mvnw -DskipAssembly -Dmaven.test.failure.ignore=true install

RUN echo "-o" >> /src/.mvn/maven.config

RUN ./mvnw -pl core test -Dtest=ActionSupportTest -Dsurefire.failIfNoSpecifiedTests=false
