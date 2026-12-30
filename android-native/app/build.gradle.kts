plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    packaging.resources.excludes += "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
    namespace = "com.media.manager621"
    compileSdk = 36
    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
    sourceSets.getByName("full").java.srcDir("src/online/java")
    sourceSets.getByName("play").java.srcDir("src/online/java")
    buildFeatures { buildConfig = true }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("net.lingala.zip4j:zip4j:2.12.0")
    implementation("com.github.junrar:junrar:8.1.2")
    implementation("com.github.luben:zstd-jni:1.5.7-6@aar")
    add("fullImplementation","com.google.zxing:core:3.5.4")
    implementation("androidx.media3:media3-exoplayer:1.8.0")
    implementation("androidx.media3:media3-session:1.8.0")
    implementation("androidx.media3:media3-ui:1.8.0")
    implementation("org.apache.commons:commons-compress:1.28.0")
    implementation("org.tukaani:xz:1.13")
    listOf("full","play").forEach { add(it+"Implementation","com.hierynomus:sshj:0.50.0") }
    listOf("full","play").forEach { add(it+"Implementation","com.hierynomus:smbj:0.15.0") }
    listOf("full","play").forEach { add(it+"Implementation","commons-net:commons-net:3.13.0") }
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation(project(":core:files"))
    testImplementation("junit:junit:4.13.2")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("com.google.android.material:material:1.12.0")
}
