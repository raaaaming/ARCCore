package kr.acda.arccore.runtime.annotation.registration

import kr.acda.arccore.api.annotation.ARCCommand as ARCCommandAnnotation
import kr.acda.arccore.api.command.ARCCommand as ARCCommandInterface
import kr.acda.arccore.api.command.CommandRegistry
import kr.acda.arccore.api.module.ModuleContainerView
import kr.acda.arccore.runtime.annotation.exception.AutoRegistrationException
import kr.acda.arccore.runtime.annotation.scanner.ScanResult
import kr.acda.arccore.runtime.annotation.validation.AnnotatedClassValidator
import kotlin.reflect.KClass

class CommandAutoRegistrar(
    private val commandRegistry: CommandRegistry,
    private val validator: AnnotatedClassValidator = AnnotatedClassValidator()
) : AutoRegistrar {

    override val handledAnnotation: KClass<out Annotation> = ARCCommandAnnotation::class

    override fun register(result: ScanResult, owner: ModuleContainerView) {
        validator.validate(result.clazz, ARCCommandAnnotation::class, ARCCommandInterface::class)

        @Suppress("UNCHECKED_CAST")
        val commandClass = result.clazz as Class<out ARCCommandInterface>
        val command = try {
            commandClass.getDeclaredConstructor().newInstance()
        } catch (e: Exception) {
            throw AutoRegistrationException(
                "Failed to instantiate command '${result.clazz.name}' for module '${owner.module.id}'", e
            )
        }
        commandRegistry.register(command, owner)
    }
}
