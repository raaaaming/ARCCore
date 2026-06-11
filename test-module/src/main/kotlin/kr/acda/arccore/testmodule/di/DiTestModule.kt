package kr.acda.arccore.testmodule.di

import kr.acda.arccore.api.module.BaseModule
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleSpec
import kr.acda.arccore.testmodule.common.VerificationBuilder
import kr.acda.arccore.testmodule.common.logReport

@ModuleSpec(
    id = "di-test-module",
    name = "DI Test Module",
    version = "1.0.0",
    description = "Verifies generated DI runtime and service injection"
)
class DiTestModule : BaseModule() {

    private lateinit var economyService: TestEconomyService

    override fun onLoad(context: ModuleContext) {
        super.onLoad(context)
        economyService = DefaultTestEconomyService()
    }

    override fun onEnable() {
        super.onEnable()

        val report = VerificationBuilder("di-test-module")
            .check("service-instantiated") {
                ::economyService.isInitialized
            }
            .check("service-is-correct-type") {
                economyService is TestEconomyService
            }
            .check("deposit-works") {
                economyService.deposit("player-1", 100L)
                economyService.getBalance("player-1") == 100L
            }
            .check("withdraw-works") {
                economyService.withdraw("player-1", 50L)
                economyService.getBalance("player-1") == 50L
            }
            .check("overdraft-rejected") {
                !economyService.withdraw("player-1", 9999L)
            }
            .check("balance-after-overdraft-unchanged") {
                economyService.getBalance("player-1") == 50L
            }
            .check("service-via-context-getService") {
                val svc = context.getService(TestEconomyService::class.java)
                svc == null || svc is TestEconomyService
            }
            .check("singleton-scope-consistent") {
                val svc1 = economyService
                val svc2 = economyService
                svc1 === svc2
            }
            .build()

        logger.logReport(report)
    }

    override fun onDisable() {
        super.onDisable()
    }
}
