# 백엔드 Docker 이미지. Render가 GitHub의 main을 받아 이 파일로 이미지를 만들고 실행한다.
# 두 단계로 나눈다: 1) JDK로 빌드 → 2) 실행에 필요한 JRE와 결과물만 담은 작은 이미지

# ---- 1단계: 빌드 ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# 소스보다 빌드 설정을 먼저 복사해 의존성을 받아 둔다.
# 소스만 바뀌었을 때는 이 단계를 캐시로 건너뛰어 빌드가 빨라진다.
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle ./gradle
RUN chmod +x gradlew && ./gradlew --no-daemon dependencies > /dev/null

# 테스트는 GitHub Actions에서 돌리므로 여기서는 실행 묶음만 만든다.
COPY src ./src
RUN ./gradlew --no-daemon installDist

# ---- 2단계: 실행 ----
FROM eclipse-temurin:21-jre
WORKDIR /app

# root가 아닌 사용자로 실행한다.
RUN useradd --system --uid 10001 app
COPY --from=build /app/build/install/careerfit-backend ./
USER app

# - TZ: 로그 시각을 한국 시간으로 (서비스 시간 계산은 코드에서 Asia/Seoul Clock을 쓴다)
# - JAVA_OPTS: Render 무료 요금제는 메모리가 512MB라 JVM이 컨테이너 메모리의 70%까지만 쓰게 하고,
#   메모리를 적게 쓰는 SerialGC를 쓴다.
ENV TZ=Asia/Seoul \
    JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC"

# Render는 PORT 환경 변수로 포트를 알려주고, 서버는 그 값을 읽는다 (AppConfig). 없으면 8080.
EXPOSE 8080
CMD ["./bin/careerfit-backend"]
