import java.io.File
import java.security.MessageDigest
import java.nio.ByteBuffer
import groovy.json.JsonSlurper

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val packagesDir: File = rootProject.layout.projectDirectory.dir("../ScriptureAlone/Resources/Packages").asFile

/**
 * A package's `wearables` term, from its plaintext header (docs/encrypted-translations.md) — no key needed.
 * Absent or "allowed" is allowed, anything else is not, exactly as the apps read it. A watch build never
 * carries a package its licence keeps off wearables; the watch would refuse to open it anyway.
 */
fun allowsWearables(file: File): Boolean = file.inputStream().use { input ->
    val preamble = input.readNBytes(14)
    val length = ByteBuffer.wrap(preamble, 10, 4).int
    val header = JsonSlurper().parseText(String(input.readNBytes(length), Charsets.UTF_8)) as Map<*, *>
    val term = (header["policy"] as? Map<*, *>)?.get("wearables")
    term == null || term == "allowed"
}

/**
 * Whether this build carries the sealed NASB 2020 — the watch's own Bible and its default, as on the
 * Apple Watch. The release workflow copies the package and key into the iOS resources from private
 * storage (docs/lockman/README.md); without them (a developer's build) the watch carries the ASV's
 * compact edition instead, so it still has something to read.
 */
val carriesNasb: Boolean = providers.gradleProperty("saNoLicensed").orNull != "true" &&
    File(packagesDir, "NASB2020.sabible").exists() && File(packagesDir, "NASB2020-signing.pub").exists() &&
    allowsWearables(File(packagesDir, "NASB2020.sabible")).also { allowed ->
        if (!allowed) logger.warn("NASB2020.sabible is licensed off wearables: the watch carries the ASV's compact edition instead")
    }

/** The build's secret seed, masked exactly as the phone's (`contentKeySeedMasked` in app/build.gradle.kts). */
val contentKeySeedMasked: String = System.getenv("SA_CONTENT_KEY_SEED").orEmpty().let { raw ->
    if (raw.isEmpty()) return@let ""
    val seed = if (raw.all { it in "0123456789abcdefABCDEF" }) raw.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        else raw.toByteArray(Charsets.UTF_8)
    val pad = MessageDigest.getInstance("SHA-256").digest("scripture-alone-seed-pad-v1".toByteArray(Charsets.UTF_8))
    seed.indices.joinToString("") { i -> "%02x".format((seed[i].toInt() xor pad[i % pad.size].toInt()) and 0xff) }
}.also { masked ->
    check(!carriesNasb || masked.isNotEmpty()) {
        "NASB2020.sabible is present but SA_CONTENT_KEY_SEED is not set: the watch's default nobody could open"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        allWarningsAsErrors.set(true)
        // Kotlin 2.5 warns on every dropped runCatching/invoke result; best-effort calls here drop them on purpose.
        freeCompilerArgs.add("-Xreturn-value-checker=disable")
    }
}

android {
    namespace = "com.blainemiller.scripturealone.wear"
    // Compose 1.13 needs the 37.1 minor API level.
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        // A Wear OS app shares its phone app's application ID: the Data Layer only connects apps with
        // the same ID and signing key.
        applicationId = "com.blainemiller.scripturealone"
        minSdk = 30
        targetSdk = 36
        // The phone and watch bundles share one package, so every uploaded bundle needs its own
        // versionCode: the watch numbers from 1,000,000 up, the phone below (scripts/play-publish.mjs).
        // The release workflow passes -PsaWearVersionCode and -PsaVersionName (the tag); local builds
        // use these.
        versionCode = providers.gradleProperty("saWearVersionCode").orNull?.toInt() ?: 1_000_005
        versionName = providers.gradleProperty("saVersionName").orNull ?: "1.0.0"
        check(versionCode!! >= 1_000_000) { "Wear OS versionCode $versionCode must be 1,000,000 or more" }
        buildConfigField("String", "CONTENT_KEY_SEED_MASKED", "\"$contentKeySeedMasked\"")
        buildConfigField("String", "WATCH_BUNDLED", if (carriesNasb) "\"NASB2020\"" else "\"ASV\"")
    }

    buildTypes.getByName("debug") {
        // JaCoCo line coverage of the JVM unit tests (android/build.gradle.kts › coverageReport).
        enableUnitTestCoverage = true
        // `-PappIdSuffix=…` suffixes the phone's debug build; the watch's follows it, so a debug pair
        // still shares one ID and can talk. Release builds never carry a suffix.
        providers.gradleProperty("appIdSuffix").orNull?.let { applicationIdSuffix = ".$it" }
    }

    // The same upload key as the phone app (SA_UPLOAD_* in ~/.gradle/gradle.properties, never the
    // repository): the Data Layer only pairs apps with the same ID *and* signing key.
    val uploadStore = providers.gradleProperty("SA_UPLOAD_STORE_FILE").orNull
    if (uploadStore != null) {
        val upload = signingConfigs.create("upload") {
            storeFile = file(uploadStore)
            storePassword = providers.gradleProperty("SA_UPLOAD_STORE_PASSWORD").get()
            keyAlias = providers.gradleProperty("SA_UPLOAD_KEY_ALIAS").get()
            keyPassword = providers.gradleProperty("SA_UPLOAD_KEY_PASSWORD").get()
        }
        buildTypes.getByName("release").signingConfig = upload
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }

    // The watch editions and the Verse of the Day list, copied in at build time (`syncWatchData`).
    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("generated/watchData").get().asFile)
    // The eight locale Bibles' compact editions (`buildWatchLocaleEditions`), so a watch with no phone
    // paired still reads Scripture in the device's language.
    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("generated/watchLocale").get().asFile)
    // The launcher icon, copied from the phone app's resources (`syncWatchIcon`) — one icon, one copy.
    sourceSets["main"].res.srcDir(layout.buildDirectory.dir("generated/watchIcon").get().asFile)
    // The Topics directory's names, descriptions and search words in each language, copied from the phone
    // app's resources (`syncWatchTopics`) — one translation, one copy.
    sourceSets["main"].res.srcDir(layout.buildDirectory.dir("generated/watchTopics").get().asFile)

    androidResources {
        // SQLite files and sealed packages must be stored uncompressed to be copied out cheaply, as in
        // the phone app.
        noCompress += listOf("sqlite", "sabible")
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    testOptions {
        // Robolectric (the Compose screens, activities, services and preferences on the JVM) reads the
        // merged resources and manifest.
        unitTests.isIncludeAndroidResources = true
        unitTests.all { test ->
            // The edition reader is proven against the very `*-Watch.sqlite` files the watch ships.
            test.systemProperty(
                "scripturealone.watchResources",
                rootProject.layout.projectDirectory.dir("../ScriptureAloneWatch/Resources").asFile.absolutePath,
            )
            test.testLogging {
                events("failed", "skipped")
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            }
        }
    }
}

/**
 * The watch's own Bible — the sealed NASB 2020 with the signing keys of every sealed translation it may
 * hold, or, without it, the ASV's compact edition (`Tools/build_companion_data.py`) — and
 * `DailyVerses.json`, copied from the iOS sources so both watches read byte-identical data, and
 * `LifeThemes.json`, the Topics directory's themes and passages (the iOS core's, as the phone has it).
 * Nothing is committed twice.
 */
val syncWatchData by tasks.registering(Sync::class) {
    if (carriesNasb) {
        from(packagesDir) {
            include("NASB2020.sabible", "NASB2020-signing.pub", "NASB1995-signing.pub", "bundled-signing.pub")
        }
    } else {
        from(rootProject.layout.projectDirectory.dir("../ScriptureAloneWatch/Resources")) {
            include("ASV-Watch.sqlite")
        }
        from(packagesDir) {
            include("NASB1995-signing.pub", "bundled-signing.pub")
        }
    }
    from(rootProject.layout.projectDirectory.dir("../ScriptureAlone/Shared")) {
        include("DailyVerses.json")
    }
    from(rootProject.layout.projectDirectory.dir("../ScriptureAloneCore/Sources/ScriptureAloneCore/Resources")) {
        include("LifeThemes.json")
    }
    into(layout.buildDirectory.dir("generated/watchData"))
}

val syncWatchIcon by tasks.registering(Sync::class) {
    from(rootProject.layout.projectDirectory.dir("app/src/main/res")) {
        include("mipmap-*/ic_launcher*", "drawable/ic_launcher_background.xml")
    }
    into(layout.buildDirectory.dir("generated/watchIcon"))
}
// `values*/life_themes.xml` of the phone app: the life themes' names, descriptions and search words in
// every language, as `R.array.life_theme_*` here too.
val syncWatchTopics by tasks.registering(Sync::class) {
    from(rootProject.layout.projectDirectory.dir("app/src/main/res")) {
        include("values*/life_themes.xml")
    }
    into(layout.buildDirectory.dir("generated/watchTopics"))
}
// The big-8 locales' Bibles as compact watch editions (`assets/locale-editions/<ID>.watchdb` — not `.sqlite`, so the APK compresses them), built
// from the iOS app's full Bibles by the same script that builds the Apple Watch's — one builder, one
// shape (`kjv_map` and `meta.language` included). A phone's own copy replaces them when it sends one.
val localeBibleIds = listOf("CUVS", "BUNGO", "LUT1912", "LSG", "RVR1909", "KRV", "BLIVRE", "RIV1927")
val buildWatchLocaleEditions by tasks.registering {
    val tool = rootProject.layout.projectDirectory.file("../Tools/build_companion_data.py")
    val bibles = rootProject.layout.projectDirectory.dir("../ScriptureAlone/Resources/Bibles")
    val out = layout.buildDirectory.dir("generated/watchLocale/locale-editions")
    inputs.file(tool)
    inputs.files(localeBibleIds.map { bibles.file("$it.sqlite") })
    outputs.dir(out)
    doLast {
        val dir = out.get().asFile
        dir.deleteRecursively()
        dir.mkdirs()
        for (id in localeBibleIds) {
            val process = ProcessBuilder("python3", tool.asFile.path, "--watch-edition", id, File(dir, "$id.watchdb").path)
                .redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().readText()
            check(process.waitFor() == 0) { "Building the $id watch edition failed:\n$output" }
        }
    }
}
tasks.named("preBuild") { dependsOn(syncWatchData, syncWatchIcon, syncWatchTopics, buildWatchLocaleEditions) }

dependencies {
    implementation(project(":shared"))
    // The sealed-package reader's Ed25519 and HKDF (compile-only in :shared), as the phone has it.
    implementation("com.google.crypto.tink:tink-android:1.24.0")

    val composeBom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    // Compose for Wear OS: the round-screen list, chips, time text and swipe-to-dismiss navigation.
    implementation("androidx.wear.compose:compose-material:1.4.0")
    implementation("androidx.wear.compose:compose-foundation:1.4.0")
    implementation("androidx.wear.compose:compose-navigation:1.4.0")
    // The system input screen (voice and keyboard) for typing a topic.
    implementation("androidx.wear:wear-input:1.2.0")

    // The Verse of the Day tile and complication.
    // Tiles 1.5+: 1.4.1 can throw a SecurityException on Wear OS 5 when targeting API 35+ (Play
    // flagged it on 1,000,002).
    implementation("androidx.wear.tiles:tiles:1.6.2")
    implementation("androidx.wear.protolayout:protolayout:1.4.2")
    implementation("androidx.wear.protolayout:protolayout-material:1.4.2")
    implementation("androidx.wear.protolayout:protolayout-expression:1.4.2")
    implementation("androidx.wear.watchface:watchface-complications-data-source-ktx:1.3.0")
    // The complications library pulls fragment 1.1.0, which Play reports as outdated.
    implementation("androidx.fragment:fragment:1.9.1")
    implementation("com.google.guava:guava:33.8.0-android")

    // Following the phone's translation and library over the Data Layer.
    implementation("com.google.android.gms:play-services-wearable:20.0.1")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    // Screens, activities and services on the JVM (src/test/resources/robolectric.properties pins the SDK).
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("org.xerial:sqlite-jdbc:3.54.1.0")
}
