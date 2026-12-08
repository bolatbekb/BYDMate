package com.bydmate.app.fork.range

/** Демо: недавний расход демо-машины (правдоподобные числа за 50 км), без обращения к машине. fork-local. */
class DemoRecentConsumption : RecentConsumptionReader {
    override suspend fun read(): RecentConsumption = RecentConsumption(electricKwh100 = DEMO_KWH100, fuelL100 = DEMO_L100)

    private companion object {
        const val DEMO_KWH100 = 24.5
        const val DEMO_L100 = 6.2
    }
}
