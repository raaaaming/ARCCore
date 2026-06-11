package kr.acda.arccore.testmodule.di

interface TestEconomyService {
    fun getBalance(playerId: String): Long
    fun deposit(playerId: String, amount: Long): Boolean
    fun withdraw(playerId: String, amount: Long): Boolean
}

class DefaultTestEconomyService : TestEconomyService {
    private val balances = mutableMapOf<String, Long>()

    override fun getBalance(playerId: String): Long = balances.getOrDefault(playerId, 0L)
    override fun deposit(playerId: String, amount: Long): Boolean {
        balances[playerId] = getBalance(playerId) + amount
        return true
    }
    override fun withdraw(playerId: String, amount: Long): Boolean {
        val current = getBalance(playerId)
        if (current < amount) return false
        balances[playerId] = current - amount
        return true
    }
}
