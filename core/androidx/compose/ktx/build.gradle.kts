plugins {
    alias(libs.plugins.nlab.android.library)
    alias(libs.plugins.nlab.android.library.compose)
    alias(libs.plugins.nlab.android.library.jacoco)
}

android {
    namespace = "com.nlab.reminder.core.androidx.compose.ktx"
}

dependencies {
    implementation(projects.core.kotlin)
    implementation(projects.core.kotlinx.coroutinesAndroid)

    implementation(libs.androidx.compose.material3)

    testImplementation(projects.testkit)
}
