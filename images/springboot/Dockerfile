# The jar is the same on every architecture, so Gradle and the unit tests run on the build machine's own architecture.
# That saves emulating them when building for another one, like tests/run.sh with PLATFORM set. CI builds every
# architecture on a runner of its own, where this changes nothing.
FROM --platform=$BUILDPLATFORM eclipse-temurin:25-jdk-alpine AS build

WORKDIR /opt/app

COPY ./gradlew ./build.gradle ./settings.gradle /opt/app/
COPY ./gradle/ /opt/app/gradle/
# Download Gradle and resolve the dependency graph in a layer of their own, so a code change doesn't start from scratch
RUN ./gradlew --no-daemon dependencies > /dev/null

COPY ./src/ /opt/app/src/
# Build and test, then unpack the jar into lib/ and a small redirect.jar: the libraries get a layer of their own
RUN ./gradlew --no-daemon build \
    && java -Djarmode=tools -jar build/libs/redirect.jar extract --destination /opt/extracted

FROM eclipse-temurin:25-jre-alpine

RUN set -x \
    && apk upgrade --no-cache \
    && addgroup -g 666 app \
    && adduser -u 666 -D -G app app

EXPOSE 7132
EXPOSE 7133
WORKDIR /opt/app

COPY --from=build /opt/extracted/lib/ /opt/app/lib/
COPY --from=build /opt/extracted/redirect.jar /opt/app/redirect.jar

USER 666

# Netty looks for its native epoll transport through JNI, and Java 24 and later warn about that unless native access
# is allowed. The heap may use 75% of the container's memory limit instead of Java's default 25%.
ENTRYPOINT ["java", "--enable-native-access=ALL-UNNAMED", "-XX:MaxRAMPercentage=75", "-jar", "/opt/app/redirect.jar"]
