import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.tasks.JavaExec
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import pl.droidsonroids.gradle.pitest.PitestPluginExtension
import pl.droidsonroids.gradle.pitest.PitestTask

internal fun Project.configurePitest() {
    applyPlugin("pitest")
    extensions.configure<PitestPluginExtension> {
        junit5PluginVersion.set("1.2.3")
        // Without the Arcmutate Kotlin plugin PIT also mutates coroutine code the compiler generates, which no test can kill.
        avoidCallsTo.set(setOf("kotlin.jvm.internal", "kotlin.ResultKt"))
        mutators.set(setOf("STRONGER"))
        targetClasses.set(setOf("com.kape.*"))
        targetTests.set(setOf("com.kape.*"))
        threads.set(Runtime.getRuntime().availableProcessors())
        outputFormats.set(setOf("XML", "HTML"))
        mutationThreshold.set(75)
        coverageThreshold.set(60)
    }
    // Fail ourselves so the error points at the HTML report instead of only the exit code.
    tasks.withType<PitestTask>().configureEach {
        isIgnoreExitValue = true
        val report = reportDir.file("index.html")
        doLast {
            val reportLink = "file://${report.get().asFile.absolutePath}"
            if ((this as JavaExec).executionResult.get().exitValue != 0) {
                throw GradleException("Pitest failed. See the report at: $reportLink")
            }
            logger.lifecycle("Pitest passed. See the report at: $reportLink")
        }
    }
}
