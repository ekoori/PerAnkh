plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// The release key never enters the repository: its keystore and password are Gradle properties
// (kept in ~/.gradle/gradle.properties) or environment variables. See DEVELOPING.md, "Release signing".
fun releaseSigning(property: String, variable: String): String? =
    providers.gradleProperty(property).orElse(providers.environmentVariable(variable)).orNull

val releaseKeystore = releaseSigning("perAnkhKeystore", "PER_ANKH_KEYSTORE")

// The version, and a version code derived from it so it always rises: 1.2.3 is 10203. Release
// steps are in RELEASING.md.
val appVersion = "0.8.0"
val appVersionCode = appVersion.split(".").map(String::toInt)
    .let { (major, minor, patch) -> major * 10_000 + minor * 100 + patch }

// Which source a build was made from. A test build installed between releases carries the last
// release's version, so About and problem reports also give the commit ("+" when there were
// uncommitted changes) and the commit's day. Outside a git checkout both are left empty.
fun git(vararg args: String): String = try {
    providers.exec {
        commandLine("git", *args)
        isIgnoreExitValue = true
    }.standardOutput.asText.get().trim()
} catch (e: Exception) {
    ""
}
val buildCommit = git("rev-parse", "--short=7", "HEAD").let { commit ->
    if (commit.isEmpty()) "" else commit + if (git("status", "--porcelain", "--untracked-files=no").isNotEmpty()) "+" else ""
}
val buildDay = git("log", "-1", "--format=%cs")

android {
    namespace = "com.krbavcic.pentalingo"
    compileSdk = 36

    defaultConfig {
        // Permanent once on Google Play. Named after hrana.app, like Hrana's own app.hrana.twa.
        applicationId = "app.hrana.perankh"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersion

        buildConfigField("String", "BUILD_COMMIT", "\"$buildCommit\"")
        buildConfigField("String", "BUILD_DAY", "\"$buildDay\"")
        buildConfigField("String", "REPORTS_URL", "\"https://perankh.hrana.app/v1/reports\"")
        // BushLines reports to the same server; each report says which app sent it (server/README.md).
        buildConfigField("String", "REPORTS_APP", "\"perankh\"")
        buildConfigField("String", "PRIVACY_URL", "\"https://perankh.hrana.app/privacy\"")
        // In the GitHub build, Settings → About asks GitHub for the newest release, and the Per Ankh
        // server (which keeps a copy of GitHub's answer) when GitHub cannot be reached. Either way it
        // links to GitHub. Test versions are GitHub's pre-releases, and only someone who has one
        // installed asks for the list (ReleaseCheck).
        buildConfigField("String", "PROJECT_URL", "\"https://github.com/ekoori/PerAnkh\"")
        buildConfigField("String", "LATEST_RELEASE_API", "\"https://api.github.com/repos/ekoori/PerAnkh/releases/latest\"")
        buildConfigField("String", "LATEST_RELEASE_MIRROR", "\"https://perankh.hrana.app/v1/latest\"")
        buildConfigField("String", "ALL_RELEASES_API", "\"https://api.github.com/repos/ekoori/PerAnkh/releases?per_page=10\"")
    }

    // Where people get the app. Google Play updates its copies itself and allows no other way (the
    // Device and Network Abuse policy), so the Play build's About page links to its Play page and
    // never looks for releases on GitHub. Same app id and key: RELEASING.md, "Where builds go".
    // Only the GitHub build asks for support: Play allows no payment links outside Play Billing
    // (RELEASING.md, "Donations").
    flavorDimensions += "store"
    productFlavors {
        create("play") {
            dimension = "store"
            buildConfigField("String", "STORE_URL", "\"https://play.google.com/store/apps/details?id=app.hrana.perankh\"")
            buildConfigField("String", "SPONSOR_URL", "null")
        }
        create("github") {
            dimension = "store"
            buildConfigField("String", "STORE_URL", "null")
            buildConfigField("String", "SPONSOR_URL", "\"https://github.com/sponsors/ekoori\"")
        }
    }

    signingConfigs {
        create("release") {
            storeFile = releaseKeystore?.let { file(it) }
            storePassword = releaseSigning("perAnkhKeystorePassword", "PER_ANKH_KEYSTORE_PASSWORD")
            keyAlias = "per-ankh"
            // keytool's default PKCS12 keystore has one password for the store and its key.
            keyPassword =
                releaseSigning("perAnkhKeyPassword", "PER_ANKH_KEY_PASSWORD") ?: storePassword
        }
    }

    buildTypes {
        release {
            // R8 shrinks, optimises and renames the code, and drops unused resources. Google Play
            // checks all three for the code (Android vitals, "DEX code optimisation": under 25%
            // in any of them can cost visibility). Renamed code makes renamed stack traces: each
            // build's mapping.txt reads them back (DEVELOPING.md, "Release builds and R8").
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (releaseKeystore != null) {
                signingConfigs.getByName("release")
            } else {
                // So the project still builds anywhere; but Android installs an update only over
                // an app signed with the same key, so this APK cannot update a published release.
                logger.warn(
                    "Per Ankh: no release key (perAnkhKeystore is not set; see DEVELOPING.md, \"Release " +
                        "signing\"). The release APK is signed with the debug key and will not " +
                        "install over a published release."
                )
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        // The clips are already MP3; compressing them again only costs time at every play.
        noCompress += "mp3"
    }

    // WayOnTest lays out real screens on this machine (Robolectric), with the app's own fonts.
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(project(":core-model"))
    implementation(project(":core-engine"))
    implementation(project(":content"))
    implementation(project(":data"))
    implementation(project(":core-ui"))
    implementation(project(":feature-path"))
    implementation(project(":feature-lesson"))
    implementation(project(":feature-codex"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
