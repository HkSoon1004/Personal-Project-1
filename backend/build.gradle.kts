plugins {
    application
}

group = "com.careerfit"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    // JSON 변환 (record DTO ↔ JSON), LocalDateTime 지원
    implementation("com.fasterxml.jackson.core:jackson-databind:2.19.2")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310:2.19.2")
    // 비밀번호 해시
    implementation("at.favre.lib:bcrypt:0.10.2")
    // 로그
    implementation("org.slf4j:slf4j-api:2.0.17")
    runtimeOnly("ch.qos.logback:logback-classic:1.5.18")

    testImplementation(platform("org.junit:junit-bom:5.12.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("org.assertj:assertj-core:3.27.3")
}

application {
    mainClass = "com.careerfit.Application"
}

// 로컬 실행(./gradlew run)용: 저장소 루트의 .env를 읽어 서버에 환경 변수로 넘긴다.
// .env는 비밀 값이 들어 있어 커밋하지 않는다 (.gitignore). 양식은 .env.example을 본다.
// 이미 설정된 진짜 환경 변수가 있으면 그 값이 우선한다. Docker·Render는 이 코드를 쓰지 않고 환경 변수를 직접 받는다.
tasks.named<JavaExec>("run") {
    val envFile = rootDir.resolve("../.env")
    if (envFile.exists()) {
        envFile.readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains("=") }
            .forEach { line ->
                val (key, value) = line.split("=", limit = 2).map { it.trim() }
                if (System.getenv(key) == null) {
                    environment(key, value)
                }
            }
    }
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

tasks.test {
    useJUnitPlatform()
}
