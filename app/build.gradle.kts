plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
val localAi = providers.gradleProperty("semesterLocalAi").map { it.toBoolean() }.orElse(false).get()
android {
    namespace = "com.semesteros.app"
    compileSdk = 36
    defaultConfig { applicationId = "com.semesteros.app"; minSdk = 26; targetSdk = 35; versionCode = 2; versionName = "0.2.0" }
    sourceSets.getByName("main").java.srcDir(if (localAi) "src/localAi/java" else "src/coreOnly/java")
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    packaging { jniLibs { pickFirsts += setOf("**/libc++_shared.so") } }
}
dependencies {
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    if (localAi) implementation("com.google.ai.edge.litertlm:litertlm-android:0.16.1")
}
