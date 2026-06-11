package kr.acda.arccore.testmodule.common

import kr.acda.arccore.api.module.ModuleLogger

fun ModuleLogger.logReport(report: VerificationReport) {
    info(report.summary())
    report.checks.forEach { check ->
        val prefix = when (check.status) {
            CheckStatus.PASS -> "[PASS]"
            CheckStatus.FAIL -> "[FAIL]"
            CheckStatus.SKIP -> "[SKIP]"
        }
        val line = "$prefix ${check.name}" + if (check.message.isNotEmpty()) ": ${check.message}" else ""
        if (check.status == CheckStatus.FAIL) warn(line) else info(line)
    }
}
