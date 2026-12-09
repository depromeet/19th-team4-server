# public-api 실행 이미지
# 멀티모듈 빌드라 저장소 루트를 빌드 컨텍스트로 쓴다.
#   docker build -f apps/public-api/Dockerfile -t moun-public-api .

# 1단계: 빌드
# JDK 버전은 build-logic의 JVM 툴체인(gradle/libs.versions.toml의 java)과 맞춘다.
FROM eclipse-temurin:25-jdk-noble AS build
WORKDIR /workspace

COPY . .

# 테스트는 CI에서 돌린다. 이미지 빌드 안에서는 Testcontainers가 쓸 Docker가 없다.
# Gradle 캐시는 BuildKit 캐시 마운트에 두어, 소스만 바뀌었을 때 의존성을 다시 받지 않게 한다.
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew :apps:public-api:bootJar -x test --no-daemon \
    && cp apps/public-api/build/libs/*.jar /workspace/app.jar

# 2단계: 실행
FROM eclipse-temurin:25-jre-noble
WORKDIR /app

RUN groupadd --system app && useradd --system --gid app --no-create-home app

COPY --from=build /workspace/app.jar app.jar

USER app
EXPOSE 8080

# 힙은 컨테이너 메모리 상한(Compose의 mem_limit) 기준 비율로 잡는다.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError"

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
