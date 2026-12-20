plugins {
    alias(libs.plugins.nlab.android.library)
    alias(libs.plugins.nlab.android.library.compose)
}

android {
    namespace = "com.nlab.reminder.core.designsystem"
}

dependencies {
    implementation(projects.core.androidx.compose.ktx)
    implementation(projects.core.androidx.compose.uiToolingPreview)

    implementation(libs.google.material)
    implementation(libs.androidx.compose.material3)
}