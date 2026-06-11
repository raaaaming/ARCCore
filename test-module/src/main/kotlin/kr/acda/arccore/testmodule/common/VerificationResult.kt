package kr.acda.arccore.testmodule.common

enum class CheckStatus { PASS, FAIL, SKIP }

data class VerificationCheck(
    val name: String,
    val status: CheckStatus,
    val message: String = "",
    val durationMs: Long = 0L
)

data class VerificationReport(
    val moduleName: String,
    val checks: List<VerificationCheck>,
    val totalMs: Long
) {
    val passed: Int get() = checks.count { it.status == CheckStatus.PASS }
    val failed: Int get() = checks.count { it.status == CheckStatus.FAIL }
    val skipped: Int get() = checks.count { it.status == CheckStatus.SKIP }
    val allPassed: Boolean get() = failed == 0

    fun summary(): String = "[$moduleName] ${passed}/${checks.size} PASS, ${failed} FAIL, ${skipped} SKIP (${totalMs}ms)"
}

class VerificationBuilder(private val moduleName: String) {
    private val checks = mutableListOf<VerificationCheck>()
    private val startMs = System.currentTimeMillis()

    fun check(name: String, block: () -> Boolean): VerificationBuilder {
        val start = System.currentTimeMillis()
        val (status, msg) = try {
            val pass = block()
            if (pass) Pair(CheckStatus.PASS, "") else Pair(CheckStatus.FAIL, "assertion failed")
        } catch (e: Exception) {
            Pair(CheckStatus.FAIL, e.message ?: e.javaClass.simpleName)
        }
        checks.add(VerificationCheck(name, status, msg, System.currentTimeMillis() - start))
        return this
    }

    fun skip(name: String, reason: String = "not applicable"): VerificationBuilder {
        checks.add(VerificationCheck(name, CheckStatus.SKIP, reason))
        return this
    }

    fun build(): VerificationReport = VerificationReport(moduleName, checks.toList(), System.currentTimeMillis() - startMs)
}
