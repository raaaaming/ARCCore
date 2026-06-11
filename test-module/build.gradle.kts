import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction

plugins {
    id("arc.module")
}

description = "ARCCore Test Module Suite — integration verification for all runtime infrastructure"

dependencies {
    compileOnly(project(":arc-scheduler"))
    compileOnly(project(":arc-zero-downtime"))
    compileOnly(project(":arc-runtime-snapshot"))
    compileOnly(project(":arc-runtime-migration"))
}

// ── Configuration-cache-safe manifest 생성 태스크 ──────────────────────
abstract class WriteModuleManifestTask : DefaultTask() {
    @get:Input abstract val moduleId: Property<String>
    @get:Input abstract val mainClass: Property<String>
    @get:OutputFile abstract val outputFile: RegularFileProperty

    @TaskAction
    fun write() {
        val id = moduleId.get()
        val main = mainClass.get()
        val file = outputFile.get().asFile
        file.parentFile.mkdirs()
        file.writeText(
            """{
  "id": "$id",
  "name": "$id",
  "version": "1.0.0",
  "main": "$main",
  "description": "ARCCore integration test module: $id",
  "apiVersion": "1.0"
}"""
        )
    }
}

// ── 테스트 모듈 목록 ────────────────────────────────────────────────────
val testModules = mapOf(
    "lifecycle-test-module"   to "kr.acda.arccore.testmodule.lifecycle.LifecycleTestModule",
    "di-test-module"          to "kr.acda.arccore.testmodule.di.DiTestModule",
    "scheduler-test-module"   to "kr.acda.arccore.testmodule.scheduler.SchedulerTestModule",
    "actor-test-module"       to "kr.acda.arccore.testmodule.actor.ActorTestModule",
    "reactive-test-module"    to "kr.acda.arccore.testmodule.reactive.ReactiveTestModule",
    "reload-test-module"      to "kr.acda.arccore.testmodule.reload.ReloadTestModule",
    "zdt-test-module"         to "kr.acda.arccore.testmodule.zdt.ZdtTestModule",
    "snapshot-test-module"    to "kr.acda.arccore.testmodule.snapshot.SnapshotTestModule",
    "migration-test-module"   to "kr.acda.arccore.testmodule.migration.MigrationTestModule",
    "distributed-test-module" to "kr.acda.arccore.testmodule.distributed.DistributedTestModule",
    "diagnostics-test-module" to "kr.acda.arccore.testmodule.diagnostics.DiagnosticsTestModule",
    "leak-test-module"        to "kr.acda.arccore.testmodule.leak.LeakTestModule",
    "stress-test-module"      to "kr.acda.arccore.testmodule.stress.StressTestModule",
    "concurrency-test-module" to "kr.acda.arccore.testmodule.concurrency.ConcurrencyTestModule",
    "sandbox-test-module"     to "kr.acda.arccore.testmodule.sandbox.SandboxTestModule"
)

// ── 모듈별 jar 태스크 자동 생성 ────────────────────────────────────────
val moduleJarTasks = testModules.map { (moduleId, mainClass) ->
    val safeName = moduleId.replace("-", "_")

    val writeManifest = tasks.register<WriteModuleManifestTask>("writeManifest_$safeName") {
        this.moduleId.set(moduleId)
        this.mainClass.set(mainClass)
        outputFile.set(
            layout.buildDirectory.file("module-manifests/$moduleId/META-INF/arc-module.json")
        )
    }

    tasks.register<Jar>("moduleJar_$safeName") {
        group = "arc-test"
        description = "Builds $moduleId jar"
        archiveBaseName.set(moduleId)
        archiveVersion.set("")
        from(sourceSets.main.get().output)
        from(writeManifest.map { it.outputFile.get().asFile.parentFile.parentFile }) {
            into("")
        }
        dependsOn(writeManifest)
    }
}

// ── 전체 빌드 ────────────────────────────────────────────────────────
tasks.register("buildAllTestModules") {
    group = "arc-test"
    description = "Builds all 15 test module jars into build/libs/"
    dependsOn(moduleJarTasks)
}
