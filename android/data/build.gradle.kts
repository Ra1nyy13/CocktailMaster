plugins {
    alias(libs.plugins.ktlint)
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.serialization)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kover)
}

val networkSmoke = providers.gradleProperty("networkSmoke").map { it == "true" }.orElse(false)
val backendOverride = providers.gradleProperty("cocktailmaster.backendUrl")

android {
    buildFeatures { buildConfig = true }
    buildTypes {
        debug {
            backendOverride.orNull?.let { url ->
                require(url.all { it.code in 33..126 && it != '"' && it != '\\' }) { "Некорректный символ в cocktailmaster.backendUrl" }
                buildConfigField("String", "BACKEND_OVERRIDE", "\"$url\"")
            }
        }
    }
    namespace = "io.github.ra1nyy13.cocktailmaster.data"
    compileSdk = 36
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "BACKEND_OVERRIDE", "null")
    }
    sourceSets {
        getByName("test").java.srcDir("src/localTestFixtures/kotlin")
        getByName("androidTest") {
            java.srcDir("src/localTestFixtures/kotlin")
            assets.srcDir("schemas")
        }
    }
    testOptions {
        unitTests.all { test ->
            test.inputs.property("networkSmoke", networkSmoke)
            test.useJUnitPlatform {
                if (networkSmoke.get()) includeTags("network-smoke") else excludeTags("network-smoke")
            }
        }
    }
}

dependencies {
    implementation(project(":domain"))
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.serialization)
    implementation(platform(libs.okhttp.bom))
    implementation(libs.okhttp.core)
    implementation(libs.okhttp.logging)
    implementation(libs.serialization.json)
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.room.testing)
    androidTestImplementation(libs.coroutines.test)
    androidTestImplementation(libs.turbine)

    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.kotlin.test.junit5)
    testImplementation(libs.junit.jupiter.params)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.turbine)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
}

ksp {
    arg(
        "room.schemaLocation",
        layout.projectDirectory
            .dir("schemas")
            .asFile.path,
    )
}

kotlin {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
}

ktlint {
    version.set(libs.versions.ktlint.get())
}
