package kr.acda.arccore.config.runtime.async

fun interface AsyncConfigDispatchStrategy {
    fun dispatch(block: suspend () -> Unit)
}
