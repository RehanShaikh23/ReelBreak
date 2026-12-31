plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Package only the extension's catalog and clips. Keep a single source for the media.
val memeAssets = layout.buildDirectory.dir("generated/reelbreak/assets")
val syncMemes by tasks.registering(Sync::class) {
    from(rootProject.projectDir.parentFile) {
        include("memes.json", "memes/*.webm")
    }
    into(memeAssets)
}

android {
    namespace = "com.reelbreak.counter"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.reelbreak.counter"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "0.2.0"
    }

    sourceSets.getByName("main").assets.srcDir(memeAssets)
    androidResources.noCompress += "webm"

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        create("preview") {
            initWith(getByName("release"))
            // Local test signature, without enabling the debugger in shared APKs.
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".preview"
            versionNameSuffix = "-preview.1"
        }
    }

    testOptions.unitTests.isIncludeAndroidResources = true
}

tasks.named("preBuild") { dependsOn(syncMemes) }

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
}
