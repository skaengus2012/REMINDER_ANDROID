plugins {
    alias(libs.plugins.nlab.android.library)
    alias(libs.plugins.nlab.android.library.compose)
}

android {
    namespace = "com.nlab.reminder.core.component.blurlayer"
}

dependencies {
    implementation(projects.core.androidx.compose.uiToolingPreview)
    implementation(projects.core.designsystem)

    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
}
