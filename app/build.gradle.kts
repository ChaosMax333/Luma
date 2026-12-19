plugins {
    id("com.android.application") version "8.9.2"
    id("org.jetbrains.kotlin.android") version "2.1.20"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.20"
    id("com.google.devtools.ksp") version "2.1.20-1.0.32"
}

val coreLab = providers.gradleProperty("grammarCoreLab").orNull == "true"
val updateRepo = providers.gradleProperty("lumaUpdateRepo").orElse("").get().trim()
require(updateRepo.isEmpty() || updateRepo.matches(Regex("[A-Za-z0-9][A-Za-z0-9-]{0,38}/[A-Za-z0-9_.-]{1,100}")) &&
    updateRepo.substringAfter('/') !in setOf(".", "..")) { "Expected -PlumaUpdateRepo=owner/repository" }
if (coreLab) {
    apply(from = rootProject.file("luma-grammar-core/android-deps.gradle.kts"))
    layout.buildDirectory.set(file("build/coreLab"))
}

android {
    sourceSets["main"].java.srcDir(if (coreLab) "src/coreLab/java" else "src/standard/java")
    if (coreLab) {
        sourceSets["debug"].manifest.srcFile("src/coreLab/AndroidManifest.xml")
        packaging.resources.excludes += "META-INF/org/languagetool/language-module.properties"
        sourceSets["androidTest"].java.srcDir("src/coreLabAndroidTest/java")
        sourceSets["debug"].res.srcDir("src/coreLab/res")
    }
    namespace = "de.luma"
    compileSdk = 35

    defaultConfig {
        applicationId = if (coreLab) "de.luma.corelab" else "de.luma"
        minSdk = if (coreLab) 31 else 29
        targetSdk = 35
        versionCode = if (coreLab) 20 else 21
        versionName = if (coreLab) "0.17.0-corelab" else "0.18.0"
        buildConfigField("String", "UPDATE_REPO", "\"${if (coreLab) "" else updateRepo}\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.maxHeapSize = "768m"
            it.jvmArgs("-XX:ActiveProcessorCount=2", "-XX:+UseSerialGC")
            it.systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { jvmToolchain(17) }
ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    if (coreLab) implementation("de.luma.core:engine:6.8")
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("com.alphacephei:vosk-android:0.3.75@aar")
    implementation("net.java.dev.jna:jna:5.18.1@aar")
    implementation(platform("androidx.compose:compose-bom:2025.05.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.room:room-runtime:2.7.1")
    implementation("androidx.room:room-ktx:2.7.1")
    ksp("androidx.room:room-compiler:2.7.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    // AndroidX test tracing needs Trace.forceEnableAppTracing in the target process.
    debugImplementation("androidx.tracing:tracing:1.1.0")
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.05.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test:runner:1.6.2")
}
androidComponents {
    if (coreLab) beforeVariants(selector().withBuildType("release")) { it.enable = false }
}
