package kr.acda.arccore.bootstrap.runtime.exception

import kr.acda.arccore.bootstrap.runtime.BootstrapPhase

class BootstrapPhaseException(
    val phase: BootstrapPhase,
    val moduleId: String,
    message: String,
    cause: Throwable? = null
) : BootstrapException(
    "Bootstrap failed at phase $phase for module '$moduleId': $message",
    cause
)
