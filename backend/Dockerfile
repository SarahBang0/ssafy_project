# 배포용 백엔드 이미지 (OPS-01.2). 테스트는 GitHub CI가 돌리므로 여기서는 jar만 만든다.
FROM eclipse-temurin:17-jdk AS build
WORKDIR /src
# 라이브러리를 먼저 받아 둔다. 코드만 바뀌면 이 단계는 다시 하지 않는다.
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN ./gradlew --no-daemon dependencies --configuration runtimeClasspath > /dev/null
COPY src src
RUN ./gradlew --no-daemon bootJar

FROM eclipse-temurin:17-jre
RUN useradd --system --no-create-home app
WORKDIR /app
COPY --from=build /src/build/libs/*.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
