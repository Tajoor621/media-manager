plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.media.manager621"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.media.manager621"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0-native-alpha"
    }
    flavorDimensions += "distribution"
    productFlavors {
        create("core") { dimension = "distribution"; buildConfigField("boolean","ALLOW_ALL_FILES","false") }
        create("full") { dimension = "distribution"; buildConfigField("boolean","ALLOW_ALL_FILES","true") }
        create("standard") {
            dimension = "distribution"
            buildConfigField("boolean", "ALLOW_ALL_FILES", "true")
        }
        create("foss") {
            dimension = "distribution"
            buildConfigField("boolean", "ALLOW_ALL_FILES", "true")
        }
        create("play") {
            dimension = "distribution"
            buildConfigField("boolean", "ALLOW_ALL_FILES", "false")
        }
        create("system") {
            dimension = "distribution"
            buildConfigField("boolean", "ALLOW_ALL_FILES", "true")
        }
    }
    buildFeatures { buildConfig = true }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation(project(":core:files"))
    testImplementation("junit:junit:4.13.2")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("com.google.android.material:material:1.14.0")
}
