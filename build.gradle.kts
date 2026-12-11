import java.util.Properties

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.ksp) apply false
    alias(libs.plugins.jetbrains.kotlin.serialization) apply false
    alias(libs.plugins.koin.compiler) apply false
}

// One version for all apps, from version.properties. The version code comes from it:
// (major * 10000 + minor * 100 + patch) * 10, plus 1 for the watch app. Google Play needs the
// phone and watch codes to differ (same package), and the watch's to be the higher one.
val versionPropertiesFile = layout.projectDirectory.file("version.properties")
val appVersion = Properties().apply { load(providers.fileContents(versionPropertiesFile).asText.get().reader()) }
    .let { props -> listOf("versionMajor", "versionMinor", "versionPatch").map { props.getProperty(it).trim().toInt() } }
require(appVersion[1] in 0..99 && appVersion[2] in 0..99) { "version.properties: minor and patch must be 0–99" }
extra["appVersionName"] = appVersion.joinToString(".")
extra["appVersionCode"] = (appVersion[0] * 10000 + appVersion[1] * 100 + appVersion[2]) * 10

/** Raises versionPatch in version.properties by one. */
abstract class BumpReleaseVersion : DefaultTask() {
    @get:Internal
    abstract val versionFile: RegularFileProperty

    @TaskAction
    fun bump() {
        val file = versionFile.get().asFile
        var next = ""
        file.writeText(
            file.readLines().joinToString("\n", postfix = "\n") { line ->
                val match = Regex("""^(\s*versionPatch\s*=\s*)(\d+)\s*$""").find(line)
                if (match == null) line else {
                    next = (match.groupValues[2].toInt() + 1).toString()
                    match.groupValues[1] + next
                }
            },
        )
        check(next.isNotEmpty()) { "No versionPatch in ${file.name}" }
        logger.lifecycle("Release built. The next release will be patch $next (version.properties).")
    }
}

// Each app's assembleRelease and bundleRelease are finalized by this task. It runs once per
// build, after all of them; if any release task fails first, it doesn't run.
val releaseAppProjects = listOf(":wear", ":phone", ":watchface")
tasks.register<BumpReleaseVersion>("bumpReleaseVersion") {
    description = "Raises the patch version after a successful release build."
    versionFile.set(versionPropertiesFile)
    mustRunAfter(releaseAppProjects.flatMap { listOf("$it:assembleRelease", "$it:bundleRelease") })
}
