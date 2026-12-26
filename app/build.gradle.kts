import com.android.build.api.artifact.SingleArtifact
import javax.xml.parsers.DocumentBuilderFactory

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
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
        versionCode = 1
        versionName = "0.0.1"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(libs.versions.jvmTarget.get())
        targetCompatibility = JavaVersion.toVersion(libs.versions.jvmTarget.get())
    }

    buildFeatures {
        compose = true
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
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.junit)
    testImplementation(libs.junit)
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

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        val checkPermissions =
            tasks.register<CheckPermissionsTask>("checkReleasePermissions") {
                group = "verification"
                description = "Checks the release manifest against the allowed permissions."
                mergedManifest = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
                // AndroidX adds this one. It is private to the app and gives access to nothing.
                allowed.add(variant.applicationId.map { "$it.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" })
            }
        tasks.named("check") { dependsOn(checkPermissions) }
    }
}
