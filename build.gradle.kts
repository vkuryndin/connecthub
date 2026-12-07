plugins {
    java
    checkstyle
    jacoco
    id("org.springframework.boot") version "4.2.0"
}

group = "org.connecthub"
version = rootProject.file("VERSION").readText().trim()

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

repositories {
    mavenCentral()
}

configurations.configureEach {
    exclude(group = "com.vaadin.external.google", module = "android-json")
}

dependencies {
    implementation(platform(org.springframework.boot.gradle.plugin.SpringBootPlugin.BOM_COORDINATES))
    // Spring Boot
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    // OpenAPI
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:3.2.1")

    // PostgreSQL
    runtimeOnly("org.postgresql:postgresql")
    runtimeOnly("org.flywaydb:flyway-database-postgresql")

    // Dependency version overrides
    constraints {
        implementation("org.apache.tomcat.embed:tomcat-embed-core:11.0.29")
        implementation("org.apache.tomcat.embed:tomcat-embed-el:11.0.29")
        implementation("org.apache.tomcat.embed:tomcat-embed-websocket:11.0.29")
        implementation("ch.qos.logback:logback-classic:1.6.8")
        implementation("ch.qos.logback:logback-core:1.6.8")

        implementation("commons-codec:commons-codec:1.23.0")

        implementation("org.postgresql:postgresql:42.7.15")
        implementation("org.hibernate.orm:hibernate-core:7.4.17.Final")
        implementation("tools.jackson.core:jackson-core:3.2.4")
        implementation("tools.jackson.core:jackson-databind:3.2.4")
        implementation("tools.jackson.dataformat:jackson-dataformat-yaml:3.2.4")

        testImplementation("org.objenesis:objenesis:3.6")
    }
    // Testing
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")

    // JSONassert backend
    testImplementation("org.json:json:20260814")
    // Testcontainers
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")

    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

checkstyle {
    toolVersion = "10.26.1"
}

tasks.register("lint") {
    group = "verification"
    description = "Runs Checkstyle on production and test Java sources."
    dependsOn(tasks.named("checkstyleMain"), tasks.named("checkstyleTest"))
}

jacoco {
    toolVersion = "0.8.16"
}

springBoot {
    buildInfo {
        excludes.set(setOf("time"))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.test {
    useJUnitPlatform()
    inputs.file(rootProject.file("VERSION"))
}
tasks.jacocoTestReport {
    dependsOn(tasks.test)

    reports {
        html.required.set(true)
        xml.required.set(true)
        csv.required.set(false)
    }
}

tasks.named<org.springframework.boot.gradle.tasks.bundling.BootJar>("bootJar") {
    archiveFileName.set("connecthub.jar")
}

val applicationVersion = project.version.toString()

tasks.register("printVersion") {
    doLast {
        println(applicationVersion)
    }
}
