package kr.acda.arccore.event.exception

class InvalidListenerException(
    message: String,
    cause: Throwable? = null
) : ListenerRegistrationException(message, cause)
