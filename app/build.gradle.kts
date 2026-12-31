import com.android.build.api.artifact.SingleArtifact
import groovy.json.JsonSlurper
import javax.xml.parsers.DocumentBuilderFactory

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "io.github.sameer745288.zorlift"
    compileSdk {
        version =
            release(
                libs.versions.compileSdk
                    .get()
                    .toInt(),
            ) {
                minorApiLevel =
                    libs.versions.compileSdkMinor
                        .get()
                        .toInt()
            }
    }

    defaultConfig {
        applicationId = "io.github.sameer745288.zorlift"
        minSdk =
            libs.versions.minSdk
                .get()
                .toInt()
        targetSdk =
            libs.versions.targetSdk
                .get()
                .toInt()
        versionCode = 4
        versionName = "1.0.0-rc.1"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(libs.versions.jvmTarget.get())
        targetCompatibility = JavaVersion.toVersion(libs.versions.jvmTarget.get())
    }

    buildFeatures {
        compose = true
    }

    // The key and its passwords live outside the project, in ~/.gradle/gradle.properties.
    // Without them the release build still works, but it is not signed.
    val storePath = providers.gradleProperty("zorlift.storeFile").orNull
    if (storePath != null) {
        signingConfigs.create("release") {
            storeFile = file(storePath)
            storePassword = providers.gradleProperty("zorlift.storePassword").get()
            keyAlias = providers.gradleProperty("zorlift.keyAlias").get()
            keyPassword = providers.gradleProperty("zorlift.keyPassword").get()
        }
    }

    buildTypes {
        debug {
            // Installs next to the real app, so testing never touches real training data.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(project(":designsystem"))
    implementation(project(":domain"))
    implementation(project(":data"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.hilt.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation)
    implementation(libs.androidx.navigation.runtime)
    implementation(libs.androidx.navigation.ui)
    implementation(libs.hilt.android)
    implementation(libs.kotlinx.serialization.json)
    ksp(libs.hilt.compiler)

    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.junit)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

/**
 * Fails if the app asks for a permission that is not on the allowed list.
 * It reads the merged manifest, because libraries can add permissions too.
 */
abstract class CheckPermissionsTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:Input
    abstract val allowed: SetProperty<String>

    @TaskAction
    fun check() {
        val manifest =
            DocumentBuilderFactory
                .newInstance()
                .newDocumentBuilder()
                .parse(mergedManifest.get().asFile)
        val requested =
            listOf("uses-permission", "uses-permission-sdk-23")
                .map(manifest::getElementsByTagName)
                .flatMap { nodes -> (0 until nodes.length).map(nodes::item) }
                .map { it.attributes.getNamedItem("android:name").nodeValue }
                .toSortedSet()
        val unexpected = requested - allowed.get()
        if (unexpected.isNotEmpty()) {
            throw GradleException(
                "Permissions that are not allowed: ${unexpected.joinToString()}. " +
                    "INTERNET is never allowed. Add any other to app/build.gradle.kts only after it is agreed.",
            )
        }
        logger.lifecycle("Permissions are fine: ${requested.joinToString()}")
    }
}

/** Fails while something in the catalogue still waits for a check, because a wrong cue could hurt someone. */
abstract class CheckCatalogueTask : DefaultTask() {
    /** Each file has one list, named after what is in it. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val catalogue: ConfigurableFileCollection

    @get:Input
    abstract val allowDrafts: Property<Boolean>

    @TaskAction
    fun check() {
        val drafts =
            catalogue
                .flatMap { (JsonSlurper().parse(it) as Map<*, *>).entries }
                .associate { (kind, items) ->
                    kind to
                        (items as List<*>)
                            .map { it as Map<*, *> }
                            .filter { it["reviewStatus"] != "checked" || it["checkedBy"] == null }
                }.filterValues { it.isNotEmpty() }
        if (drafts.isEmpty()) return
        val counts = drafts.entries.joinToString { (kind, items) -> "${items.size} $kind" }
        val ids = drafts.values.flatten().joinToString(limit = 60) { it["id"].toString() }
        val message = "$counts have not been checked: $ids."
        if (!allowDrafts.get()) {
            throw GradleException("$message For a build that nobody else gets, add -Pzorlift.allowDrafts=true.")
        }
        logger.warn("$message Do not give this build to anyone else.")
    }
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        val checkPermissions =
            tasks.register<CheckPermissionsTask>("checkReleasePermissions") {
                group = "verification"
                description = "Checks the release manifest against the allowed permissions."
                mergedManifest = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
                allowed.addAll(
                    "android.permission.FOREGROUND_SERVICE",
                    "android.permission.FOREGROUND_SERVICE_SPECIAL_USE",
                    "android.permission.POST_NOTIFICATIONS",
                    "android.permission.RECEIVE_BOOT_COMPLETED",
                    "android.permission.VIBRATE",
                    "android.permission.WAKE_LOCK",
                )
                // AndroidX adds this one. It is private to the app and gives access to nothing.
                allowed.add(variant.applicationId.map { "$it.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" })
            }
        tasks.named("check") { dependsOn(checkPermissions) }

        val checkCatalogue =
            tasks.register<CheckCatalogueTask>("checkReleaseCatalogue") {
                group = "verification"
                description =
                    "Checks that someone has looked at every exercise, plan, food, recipe and meal in the release."
                catalogue.from(
                    rootProject.files(
                        listOf("exercises", "plans", "foods", "recipes", "meals").map { "catalogue/$it.json" },
                    ),
                )
                allowDrafts = providers.gradleProperty("zorlift.allowDrafts").map { it.toBoolean() }.orElse(false)
            }
        tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(checkCatalogue) }
    }
}
