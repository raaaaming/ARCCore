package kr.acda.arccore.testmodule

object TestModuleRegistry {
    val ALL_MODULE_IDS = listOf(
        "lifecycle-test-module",
        "di-test-module",
        "scheduler-test-module",
        "reload-test-module",
        "zdt-test-module",
        "snapshot-test-module",
        "migration-test-module",
        "diagnostics-test-module",
        "leak-test-module",
        "actor-test-module",
        "reactive-test-module",
        "distributed-test-module",
        "stress-test-module",
        "concurrency-test-module",
        "sandbox-test-module"
    )

    val CORE_MODULE_IDS = listOf(
        "lifecycle-test-module",
        "di-test-module",
        "scheduler-test-module",
        "reload-test-module"
    )

    val RUNTIME_MODULE_IDS = listOf(
        "zdt-test-module",
        "snapshot-test-module",
        "migration-test-module"
    )

    val STRESS_MODULE_IDS = listOf(
        "stress-test-module",
        "concurrency-test-module"
    )
}
