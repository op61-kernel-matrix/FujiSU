import com.android.build.api.dsl.ApplicationDefaultConfig
import com.android.build.api.dsl.CommonExtension
import com.android.build.gradle.api.AndroidBasePlugin
import java.io.ByteArrayOutputStream

plugins {
    alias(libs.plugins.agp.app) apply false
    alias(libs.plugins.agp.lib) apply false
    alias(libs.plugins.kotlin) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.lsplugin.cmaker)
}

cmaker {
    default {
        arguments.addAll(
            arrayOf(
                "-DANDROID_STL=none",
            )
        )
        abiFilters("arm64-v8a", "x86_64", "riscv64")
    }
    buildTypes {
        if (it.name == "release") {
            arguments += "-DDEBUG_SYMBOLS_PATH=${layout.buildDirectory.asFile.get().absolutePath}/symbols"
        }
    }
}

val androidMinSdkVersion = 26
val androidTargetSdkVersion = 36
val androidCompileSdkVersion = 36
val androidBuildToolsVersion = "36.1.0"
val androidCompileNdkVersion by extra(libs.versions.ndk.get())
val androidSourceCompatibility = JavaVersion.VERSION_21
val androidTargetCompatibility = JavaVersion.VERSION_21
fun runGit(vararg args: String): String? {
    return try {
        // Sanitize the environment: inherited GIT_CONFIG_* pairs from the
        // launching shell can be half-set (COUNT without VALUE) and make git
        // exit 128 — strip them so version resolution never silently falls back.
        val pb = ProcessBuilder(listOf("git") + args)
        val env = pb.environment()
        env.keys.filter { it.startsWith("GIT_CONFIG") }.forEach { env.remove(it) }
        val process = pb.start()
        val out = process.inputStream.bufferedReader().use { it.readText().trim() }
        process.waitFor()
        if (process.exitValue() == 0 && out.isNotEmpty()) out else null
    } catch (e: Exception) {
        null
    }
}

// First FujiSU commit — version codes count only our own history, so CI
// builds read 30001, 30002, ... instead of inheriting upstream's ~37k count.
val fujisuBaseCommit = "f4c4e914"

fun getGitCommitCount(): Int {
    val ours = runGit("rev-list", "--count", "$fujisuBaseCommit..HEAD")?.toIntOrNull()
    return (ours ?: 0) + 1
}

val managerVersionCode by extra(getVersionCode())
val managerVersionName by extra(getVersionName())

fun getGitDescribe(): String {
    // FujiSU releases are tagged "fujisu-v1.0.0" style. That namespace can never
    // collide with upstream KernelSU-Next tags (v1.x/v3.x) inherited in history,
    // so a describe hit always means one of OUR releases. Without a tag we report
    // the base product version — never a bare commit hash.
    val describe = runGit("describe", "--tags", "--match", "fujisu-v*")
    return describe?.removePrefix("fujisu-v") ?: "1.0.0"
}

fun getVersionCode(): Int {
    val commitCount = getGitCommitCount()
    val major = 1
    return major * 30000 + commitCount
}

fun getVersionName(): String {
    return getGitDescribe()
}

subprojects {
    plugins.withType(AndroidBasePlugin::class.java) {
        extensions.configure(CommonExtension::class.java) {
            compileSdk = androidCompileSdkVersion
            ndkVersion = androidCompileNdkVersion

            defaultConfig {
                minSdk = androidMinSdkVersion
                if (this is ApplicationDefaultConfig) {
                    targetSdk = androidTargetSdkVersion
                    versionCode = managerVersionCode
                    versionName = managerVersionName
                }
                ndk {
                    abiFilters += listOf("arm64-v8a", "x86_64", "riscv64")
                }
            }

            lint {
                abortOnError = true
                checkReleaseBuilds = false
            }

            compileOptions {
                sourceCompatibility = androidSourceCompatibility
                targetCompatibility = androidTargetCompatibility
            }
        }
    }
}
