/*
 * Copyright (C) 2022 The N's lab Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
plugins {
    alias(libs.plugins.nlab.android.application)
    alias(libs.plugins.nlab.android.application.compose)
    // alias(libs.plugins.nlab.android.application.jacoco) // Plugin not used as there are currently no tests
    alias(libs.plugins.nlab.android.hilt)
    alias(libs.plugins.dependency.guard)
    alias(libs.plugins.ksp)
    id("kotlin-parcelize")
}

android {
    namespace = "com.nlab.reminder"

    defaultConfig {
        applicationId = namespace
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        debug {
            isDebuggable = true
            isMinifyEnabled = false
            applicationIdSuffix = ".debug"
        }

        release {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("debug") // TODO make release key..
        }

        all {
            if (isMinifyEnabled) {
                proguardFiles(
                    getDefaultProguardFile("proguard-android-optimize.txt"),
                    "proguard-rules.pro"
                )
            }
        }
    }
}

// Fails when the libraries of the release app differ from app/dependencies/releaseRuntimeClasspath.txt.
// See docs/guidelines/dependency-guard.md.
dependencyGuard {
    configuration("releaseRuntimeClasspath") {
        // Debug and test only. They must never ship.
        val blockedGroups = setOf(
            "app.cash.turbine",
            "com.squareup.leakcanary",
            "io.github.openflocon",
            "io.mockk"
        )
        // Whole names, because release does use ui-tooling-preview.
        val blockedLibraries = setOf(
            "androidx.compose.runtime:runtime-tracing",
            "androidx.compose.ui:ui-tooling",
            "com.github.javafaker:javafaker",
            "junit:junit"
        )
        val blockedModules = setOf(":statekit:test", ":testkit")

        // Gets ":project:path" for a module and "group:artifact:version" for a library.
        allowedFilter = { name ->
            if (name.startsWith(":")) {
                name !in blockedModules && !name.endsWith("-test")
            } else {
                name.substringBefore(":") !in blockedGroups && name.substringBeforeLast(":") !in blockedLibraries
            }
        }
    }
}

dependencies {
    implementation(projects.core.android)
    implementation(projects.core.androidx.fragment)
    implementation(projects.core.androidx.navigationCompose)
    implementation(projects.core.androidx.recyclerview)
    implementation(projects.core.annotation)
    implementation(projects.core.component.currenttime)
    implementation(projects.core.component.schedulelist)
    implementation(projects.core.component.usermessage)
    implementation(projects.core.component.usermessageEventbus)
    implementation(projects.core.dataDi)
    implementation(projects.core.designsystem)
    implementation(projects.core.kotlinx.coroutinesDi)
    implementation(projects.core.kotlin)
    implementation(projects.core.kotlinx.coroutinesAndroid)
    implementation(projects.core.translation)
    implementation(projects.core.ui)
    implementation(projects.statekit.foundation)

    implementation(projects.feature.all.impl)
    implementation(projects.feature.home.impl)
    implementation(projects.feature.home.api)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.cardview)
    implementation(libs.androidx.constaintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.startup.runtime)
    implementation(libs.coil.kt)
    implementation(libs.google.material)
    implementation(libs.timber)

    // TODO: Change to implementation when a Microbenchmark or Macrobenchmark module is added. Benchmarks run on
    //  non-debuggable builds, which do not get debugImplementation. Decide then whether release strips the
    //  compiler-injected tracing calls with the ProGuard rule in the APK size overhead section.
    //  https://developer.android.com/develop/ui/compose/tooling/tracing
    debugImplementation(libs.androidx.compose.runtime.tracing)
    debugImplementation(libs.flocon)
    debugImplementation(libs.flocon.network.core)
    debugImplementation(libs.flocon.okhttp)
    debugImplementation(libs.squeare.leakcanary)

    testImplementation(projects.testkit)
    testImplementation(projects.core.kotlinTest)
    androidTestImplementation(projects.core.local)
    androidTestImplementation(projects.testkit)
    androidTestImplementation(libs.javafaker)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
}