/*
 * Copyright (C) 2026 The N's lab Open Source Project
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
    alias(libs.plugins.nlab.android.test)
    alias(libs.plugins.androidx.baselineprofile)
}

private val managedDeviceName = "pixel6Api33"

android {
    namespace = "com.nlab.reminder.baselineprofile"

    defaultConfig {
        minSdk = 28 // Macrobenchmark and Baseline Profile generation do not support lower versions.
    }

    targetProjectPath = ":app"

    testOptions.managedDevices.localDevices {
        create(managedDeviceName) {
            device = "Pixel 6"
            apiLevel = 33
            systemImageSource = "aosp"
        }
    }
}

baselineProfile {
    // Generates on the managed device by default, so that CI and every machine use the same environment.
    // -PbaselineProfile.useConnectedDevice=true uses a connected device instead (rooted, or API 33+).
    val useConnectedDevice = providers.gradleProperty("baselineProfile.useConnectedDevice")
        .map(String::toBoolean)
        .getOrElse(false)
    useConnectedDevices = useConnectedDevice
    if (useConnectedDevice.not()) {
        managedDevices += managedDeviceName
    }
}

dependencies {
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.androidx.test.junit)
    implementation(libs.androidx.test.runner)
    implementation(libs.androidx.test.uiautomator)
}
