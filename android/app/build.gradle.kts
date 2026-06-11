plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

import java.util.Properties

val backendEnvFile = rootProject.layout.projectDirectory.file("../backend/.env").asFile
val backendEnv = Properties()
if (backendEnvFile.exists()) {
    backendEnvFile.readLines()
        .filter { line -> line.isNotBlank() && !line.trimStart().startsWith("#") && line.contains("=") }
        .forEach { line ->
            val key = line.substringBefore("=").trim()
            val value = line.substringAfter("=").trim().trim('"', '\'')
            backendEnv.setProperty(key, value)
        }
}

android {
    namespace = "com.iljo.lifecoach.healthconnect"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.iljo.lifecoach.healthconnect"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField(
            "String",
            "OPENAI_API_KEY",
            "\"${(backendEnv.getProperty("OPENAI_API_KEY") ?: "").replace("\\", "\\\\").replace("\"", "\\\"")}\""
        )
        buildConfigField(
            "String",
            "OPENAI_MODEL",
            "\"${backendEnv.getProperty("OPENAI_MODEL", "gpt-4o-mini").replace("\\", "\\\\").replace("\"", "\\\"")}\""
        )
        buildConfigField(
            "String",
            "GOOGLE_MAPS_API_KEY",
            "\"${(backendEnv.getProperty("GOOGLE_MAPS_API_KEY") ?: "").replace("\\", "\\\\").replace("\"", "\\\"")}\""
        )
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    kotlin {
        jvmToolchain(17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.05.01"))
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.health.connect:connect-client:1.1.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
