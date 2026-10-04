plugins {
    kotlin("jvm") version "2.3.21"
    kotlin("plugin.spring") version "2.3.21"
    kotlin("plugin.jpa") version "2.3.21"
    id("org.springframework.boot") version "4.0.6"
    id("io.spring.dependency-management") version "1.1.7"
    id("org.jlleitschuh.gradle.ktlint") version "14.2.0"
    id("com.google.devtools.ksp") version "2.3.9"
    jacoco
}

group = "org.forestware"
version = "1.0.0"
description = "ledger-api-v3"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

// Spring Cloud 2025.1.x is the first release train compatible with Spring
// Boot 4.0.x (2025.0.x only supports Boot 3.5). Check for newer 2025.1.x
// patch releases before bumping: https://github.com/spring-cloud/spring-cloud-release/wiki
dependencyManagement {
    imports {
        mavenBom("org.springframework.cloud:spring-cloud-dependencies:2025.1.1")
    }
}

dependencies {
    ksp("io.github.openfeign.querydsl:querydsl-ksp-codegen:6.11")

    implementation("io.github.openfeign.querydsl:querydsl-jpa:6.11")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.springframework.boot:spring-boot-starter-graphql")
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")
    // Pulls OpenBao secrets into the environment at startup via Kubernetes
    // auth; OpenBao is Vault-API-compatible so the Vault client works as-is.
    implementation("org.springframework.cloud:spring-cloud-starter-vault-config")
    // Database secrets engine: generates short-lived DB credentials on the
    // fly instead of reading a static username/password from Vault.
    implementation("org.springframework.cloud:spring-cloud-vault-config-databases")
    implementation("org.flywaydb:flyway-database-postgresql")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("org.springframework:spring-jdbc")
    implementation("tools.jackson.module:jackson-module-kotlin")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    runtimeOnly("org.postgresql:postgresql")

    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("org.springframework.boot:spring-boot-starter-flyway-test")
    testImplementation("org.springframework.boot:spring-boot-starter-graphql-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation(kotlin("test"))
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-Xjsr305=strict",
            "-Xannotation-default-target=param-property",
        )
    }

    sourceSets.main {
        kotlin.srcDir("build/generated/ksp/main/kotlin")
    }
    sourceSets.test {
        kotlin.srcDir("build/generated/ksp/test/kotlin")
    }
}

ktlint {
    filter {
        exclude { it.file.path.contains("/build/generated/") }
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
    jvmArgs("-XX:+EnableDynamicAgentLoading", "-Xshare:off")
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)

    classDirectories.setFrom(
        files(
            classDirectories.files.map {
                fileTree(it) {
                    exclude(
                        "**/QAppUser.class",
                        "**/QMoney.class",
                        "**/QAccount.class",
                        "**/QCategory.class",
                        "**/QTransaction.class",
                        "**/QIncome.class",
                        "**/QExpense.class",
                        "**/QTransfer.class",
                    )
                }
            },
        ),
    )

    reports {
        xml.required.set(true)
        html.required.set(true)
        csv.required.set(true)
    }
}
