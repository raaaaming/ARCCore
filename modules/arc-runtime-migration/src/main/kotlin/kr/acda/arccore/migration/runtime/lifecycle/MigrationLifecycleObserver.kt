package kr.acda.arccore.migration.runtime.lifecycle

fun interface MigrationLifecycleObserver {
    fun onMigrationEvent(event: MigrationLifecycleEvent)
}
