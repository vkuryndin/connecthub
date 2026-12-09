plugins {
    application
    jacoco
}

group = "org.connecthub"
version = rootProject.file("VERSION").readText().trim()

java {
    toolchain { languageVersion = JavaLanguageVersion.of(17) }
}

application {
    mainClass.set("org.connecthub.ConnectHubApplication")
    applicationName = "connecthub"
}

distributions { main { distributionBaseName.set("connecthub") } }

repositories {
    // Shared CI runners can hit Maven Central's per-IP download limit.
    maven {
        name = "GoogleCloudMavenCentral"
        url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
    }
    mavenCentral()
}

val swaggerVersion = "5.35.1"

dependencies {
    implementation("io.javalin:javalin:7.3.0")
    compileOnly("org.jetbrains:annotations:13.0")
    implementation(platform("org.eclipse.jetty:jetty-bom:12.1.15"))
    implementation(platform("tools.jackson:jackson-bom:3.3.0"))
    implementation("tools.jackson.core:jackson-databind")
    implementation("tools.jackson.dataformat:jackson-dataformat-yaml")
    implementation("com.zaxxer:HikariCP:7.1.0")
    implementation("org.hibernate.orm:hibernate-core:7.4.17.Final")
    implementation("org.hibernate.validator:hibernate-validator:9.1.6.Final")
    runtimeOnly("org.glassfish.expressly:expressly:6.0.0")
    implementation("org.flywaydb:flyway-core:12.11.0")
    runtimeOnly("org.flywaydb:flyway-database-postgresql:12.11.0")
    runtimeOnly("org.postgresql:postgresql:42.7.15")
    implementation("org.slf4j:slf4j-api:2.0.20")
    runtimeOnly("ch.qos.logback:logback-classic:1.6.8")
    runtimeOnly("org.webjars:swagger-ui:$swaggerVersion")

    constraints {
        implementation("ch.qos.logback:logback-core:1.6.8")
        implementation("commons-codec:commons-codec:1.23.0")
        testImplementation("org.objenesis:objenesis:3.6")
    }
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.mockito:mockito-core:5.24.0")
    testImplementation("ch.qos.logback:logback-classic:1.6.8")
    testImplementation("org.json:json:20260814")
    testImplementation("org.testcontainers:testcontainers-postgresql:2.0.5")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter:2.0.5")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

jacoco { toolVersion = "0.8.16" }

val applicationVersion = project.version.toString()
val buildInfoDirectory = layout.buildDirectory.dir("generated/build-info")
// The same version is consumed by the HTTP diagnostics, OpenAPI and release tags.
val generateBuildInfo = tasks.register("generateBuildInfo") {
    inputs.file(rootProject.file("VERSION"))
    inputs.property("swaggerVersion", swaggerVersion)
    outputs.dir(buildInfoDirectory)
    doLast {
        val file = buildInfoDirectory.get().file("META-INF/build-info.properties").asFile
        file.parentFile.mkdirs()
        file.writeText("build.name=connecthub\nbuild.version=$applicationVersion\nbuild.swagger.version=$swaggerVersion\n")
    }
}
sourceSets.main { resources.srcDir(generateBuildInfo) }
tasks.processResources { dependsOn(generateBuildInfo) }

// Cache downloaded JVM dependencies in a Docker layer shared by the app and test images.
tasks.register("prepareDockerDependencies") {
    val classpaths = listOf("compileClasspath", "runtimeClasspath", "testCompileClasspath",
        "testRuntimeClasspath", "jacocoAgent", "jacocoAnt").map(configurations::named)
    doLast { classpaths.forEach { it.get().resolve() } }
}

tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }
tasks.test {
    useJUnitPlatform()
    testLogging.events("passed", "skipped", "failed")
    inputs.file(rootProject.file("VERSION"))
    inputs.property("runIntegrationTests", providers.environmentVariable("RUN_INTEGRATION_TESTS").orElse("false"))
}
tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        html.required.set(true)
        xml.required.set(true)
        csv.required.set(false)
    }
}
tasks.jar { archiveFileName.set("connecthub.jar") }
tasks.build { dependsOn(tasks.installDist) }
tasks.register("printVersion") { doLast { println(applicationVersion) } }
