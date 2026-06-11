package kr.acda.arccore.runtime

@Deprecated(
    message = "Use kr.acda.arccore.runtime.lifecycle.ModuleRuntime from the lifecycle sub-package",
    replaceWith = ReplaceWith(
        "kr.acda.arccore.runtime.lifecycle.ModuleRuntime",
        "kr.acda.arccore.runtime.lifecycle.ModuleRuntime"
    ),
    level = DeprecationLevel.WARNING
)
typealias ModuleRuntime = kr.acda.arccore.runtime.lifecycle.ModuleRuntime
