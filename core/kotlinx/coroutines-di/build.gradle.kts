plugins {
    alias(libs.plugins.nlab.android.library)
    alias(libs.plugins.nlab.android.hilt)
}

android {
    namespace = "com.nlab.reminder.core.kotlinx.coroutines.di"
}

dependencies {
    implementation(projects.core.kotlinx.coroutines)
    implementation(libs.kotlinx.coroutines.android)
}