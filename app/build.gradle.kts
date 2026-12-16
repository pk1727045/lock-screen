import java.util.Properties
import com.android.build.api.artifact.SingleArtifact

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}
val keys = Properties().apply { rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) } }
fun key(name: String, env: String): String = System.getenv(env) ?: keys.getProperty(name) ?: error("Missing release signing $name. Run scripts/ensure_keystore.sh")
android {
    namespace = "com.zenlock"
    compileSdk = 35
    defaultConfig { applicationId = "com.zenlock"; minSdk = 26; targetSdk = 35; versionCode = 2; versionName = "1.1.0"; resourceConfigurations += listOf("en") }
    signingConfigs {
        create("release") {
            storeFile = file(key("storeFile", "ZENLOCK_STORE_FILE"))
            storePassword = key("storePassword", "ZENLOCK_STORE_PASSWORD")
            keyAlias = key("keyAlias", "ZENLOCK_KEY_ALIAS")
            keyPassword = key("keyPassword", "ZENLOCK_KEY_PASSWORD")
            enableV1Signing = true; enableV2Signing = true; enableV3Signing = true
        }
    }
    buildTypes { release { isDebuggable = false; isMinifyEnabled = true; isShrinkResources = true; signingConfig = signingConfigs.getByName("release"); proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    lint { abortOnError = true; checkReleaseBuilds = true; warningsAsErrors = false }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}
dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui); implementation(libs.compose.material3)
    implementation(libs.activity); implementation(libs.lifecycle.runtime); implementation(libs.lifecycle.viewmodel)
    implementation(libs.core); implementation(libs.coroutines)
    testImplementation(libs.junit)
    testImplementation(libs.json)
}
val allowedPermissions = setOf("android.permission.POST_NOTIFICATIONS", "android.permission.FOREGROUND_SERVICE", "android.permission.FOREGROUND_SERVICE_SPECIAL_USE", "android.permission.RECEIVE_BOOT_COMPLETED", "android.permission.SCHEDULE_EXACT_ALARM", "android.permission.VIBRATE")
androidComponents.onVariants(androidComponents.selector().withBuildType("release")) { variant ->
    val merged = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
    val verify = tasks.register("verifyReleaseManifest") {
        inputs.file(merged)
        doLast {
            val factory = javax.xml.parsers.DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            val doc = factory.newDocumentBuilder().parse(merged.get().asFile)
            val nodes = doc.getElementsByTagName("uses-permission")
            val permissions = (0 until nodes.length).map { (nodes.item(it) as org.w3c.dom.Element).getAttributeNS("http://schemas.android.com/apk/res/android", "name") }
            check(permissions.all { it in allowedPermissions }) { "Unapproved permissions: ${permissions - allowedPermissions}" }
            val extra = doc.getElementsByTagName("uses-permission-sdk-23")
            check(extra.length == 0) { "SDK-specific permissions not allowed" }
            val application = doc.getElementsByTagName("application").item(0) as org.w3c.dom.Element
            check(application.getAttributeNS("http://schemas.android.com/apk/res/android", "debuggable") != "true")
            println("Release manifest permission allowlist PASS: $permissions; non-debuggable PASS")
        }
    }
    tasks.matching { it.name == "assembleRelease" }.configureEach { dependsOn(verify) }
}
