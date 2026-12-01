
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(ktorLibs.plugins.ktor)
    alias(libs.plugins.kotlin.serialization)
}

group = "com.cocktailmaster"
version = "1.0.0-SNAPSHOT"

application {
    mainClass = "io.ktor.server.netty.EngineMain"
}

kotlin {
    jvmToolchain(21)
}
dependencies {
    implementation(ktorLibs.serialization.kotlinx.json)
    implementation(ktorLibs.server.auth)
    implementation(ktorLibs.server.callId)
    implementation(ktorLibs.server.callLogging)
    implementation(ktorLibs.server.contentNegotiation)
    implementation(ktorLibs.server.core)
    implementation(ktorLibs.server.netty)
    implementation(ktorLibs.server.statusPages)
    implementation(libs.logback.classic)

    testImplementation(kotlin("test"))
    testImplementation(ktorLibs.server.testHost)


    implementation(libs.exposed.core)
    implementation(libs.exposed.jdbc)

    implementation(libs.hikari.cp)
    implementation(libs.postgresql.jdbc)

    implementation(libs.flyway.core)
    implementation(libs.flyway.postgresql)

}

// Bruno выполняется отдельной задачей с временным сервером и тестовой схемой.
tasks.register<JavaExec>("brunoTest") {
    group = "verification"
    description = "Run the Bruno collection against an isolated test server"
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass = "support.BrunoTestServerKt"
    javaLauncher = javaToolchains.launcherFor {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
    args(rootProject.file("bruno"), layout.buildDirectory.file("reports/bruno/junit.xml").get().asFile)
}
