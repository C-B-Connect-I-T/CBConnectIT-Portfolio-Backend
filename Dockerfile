# Stage 1: Cache Gradle dependencies
FROM eclipse-temurin:21-jdk AS cache
RUN mkdir -p /home/gradle/cache_home
ENV GRADLE_USER_HOME=/home/gradle/cache_home
COPY gradlew build.gradle.* settings.gradle.* gradle.properties /home/gradle/app/
COPY gradle /home/gradle/app/gradle
WORKDIR /home/gradle/app
# Use the wrapper so Docker builds with the same Gradle version as local and CI builds
RUN ./gradlew dependencies --no-daemon

# Stage 2: Build Application
FROM eclipse-temurin:21-jdk AS build
COPY --from=cache /home/gradle/cache_home /root/.gradle
WORKDIR /usr/src/app
COPY . /home/gradle/src
WORKDIR /home/gradle/src
# Build the fat JAR without running tests (Jenkins already ran them before building this image)
RUN ./gradlew build -x test --no-daemon

# Stage 3: Create the Runtime Image
FROM amazoncorretto:21 AS runtime
EXPOSE 8080:8080
RUN mkdir /app
COPY --from=build /home/gradle/src/build/libs/*-all.jar /app/app.jar
ENTRYPOINT ["java","-jar","/app/app.jar"]
