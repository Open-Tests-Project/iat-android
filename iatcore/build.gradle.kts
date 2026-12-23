import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// The core of the IAT app, without Android: plain Kotlin that runs on any JVM,
// so its tests need no device and no emulator.
plugins {
    kotlin("jvm") version "2.5.0"
    kotlin("plugin.serialization") version "2.5.0"
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    testImplementation(kotlin("test"))
}

// Bytecode an Android app can use, whichever JDK runs the build.
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        allWarningsAsErrors.set(true)
    }
}

tasks.test {
    useJUnitPlatform()
    // One test needs data that is not kept here, and is skipped without it:
    // see ScoringCheckTest.
    inputs.property("scoringCheck", System.getenv("IAT_SCORING_CHECK") ?: "")
    // Set to a folder, the scripted example sessions and their tables are
    // written there: see ExportExamplesTest.
    inputs.property("writeExamples", System.getenv("IAT_WRITE_EXAMPLES") ?: "")
    testLogging {
        events("failed", "skipped")
        showStandardStreams = true
    }
}
