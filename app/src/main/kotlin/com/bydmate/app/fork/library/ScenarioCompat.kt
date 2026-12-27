package com.bydmate.app.fork.library

import com.bydmate.app.data.automation.SharedRule
import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.fork.automation.STREAMTUBE_PACKAGE
import com.bydmate.app.fork.automation.YAMUSIC_CAR_PACKAGE
import com.bydmate.app.fork.automation.isVersionAtLeast

// fork: the scenario library — does a ready scenario fit this car and this build? Checked on every card, before adding.

/** One finding of the check. [BLOCK] stops «Добавить»; [WARN] lets it through with a note. */
enum class CompatLevel { OK, WARN, BLOCK, UNKNOWN }

sealed class CompatFinding(val level: CompatLevel) {
    /** BYDMate is older than [min]. */
    data class AppTooOld(val min: String) : CompatFinding(CompatLevel.BLOCK)
    /** The scenario is for EV / PHEV and this car is the other kind. */
    data class WrongVehicle(val wanted: LibraryVehicle) : CompatFinding(CompatLevel.WARN)
    /** The car gives no value for the condition [param] right now. */
    data class NoSensor(val param: String) : CompatFinding(CompatLevel.WARN)
    /** No data from the car at all (no ADB, demo, parked off): sensors cannot be checked. */
    object NoCarData : CompatFinding(CompatLevel.UNKNOWN)
    /** This build does not know the car command [command]. */
    data class UnknownCommand(val command: String) : CompatFinding(CompatLevel.WARN)
    /** [app] is not installed. */
    data class AppMissing(val app: String) : CompatFinding(CompatLevel.WARN)
    /** [app] [installed] is older than [min]. */
    data class AppOld(val app: String, val installed: String, val min: String) : CompatFinding(CompatLevel.WARN)
}

/** What the check may look at; the defaults of [ScenarioCompat.check] are the live app, tests pass their own. */
interface CompatEnv {
    val appVersion: String
    val vehicle: VehicleKind
    /** The live value of an automation parameter; null = no value; [hasCarData] false = nothing read at all. */
    fun paramValue(param: String): Double?
    val hasCarData: Boolean
    fun commandKnown(command: String): Boolean
    fun installedVersion(pkg: String): String?
}

object ScenarioCompat {
    /** Apps a «needs» line may name, by the name it starts with. */
    private val APPS = mapOf("Я.Музыка Car" to YAMUSIC_CAR_PACKAGE, "StreamTube" to STREAMTUBE_PACKAGE)

    /** Conditions that are not car sensors (time, places, voice, BYDMate start …): nothing to look for. */
    private const val SENSOR_KIND = "param"

    /** Commands of the car: the plain actions (`kind = param`). */
    private const val COMMAND_KIND = "param"

    fun check(item: LibraryItem, rule: SharedRule?, env: CompatEnv): List<CompatFinding> = buildList {
        if (item.minApp.isNotBlank() && !isVersionAtLeast(env.appVersion, item.minApp)) add(CompatFinding.AppTooOld(item.minApp))
        vehicle(item.vehicle, env.vehicle)?.let(::add)
        if (rule != null) addAll(sensors(rule, env))
        if (rule != null) {
            rule.actions.filter { it.kind == COMMAND_KIND && it.command.isNotBlank() && !env.commandKnown(it.command) }
                .map { it.command }.distinct().forEach { add(CompatFinding.UnknownCommand(it)) }
        }
        addAll(apps(item.needs, env))
    }

    /** The worst level of [findings]; OK when there are none. */
    fun verdict(findings: List<CompatFinding>): CompatLevel = when {
        findings.any { it.level == CompatLevel.BLOCK } -> CompatLevel.BLOCK
        findings.any { it.level == CompatLevel.WARN } -> CompatLevel.WARN
        findings.any { it.level == CompatLevel.UNKNOWN } -> CompatLevel.UNKNOWN
        else -> CompatLevel.OK
    }

    private fun vehicle(wanted: LibraryVehicle, kind: VehicleKind): CompatFinding? = when {
        wanted == LibraryVehicle.ANY || kind == VehicleKind.UNKNOWN -> null
        wanted == LibraryVehicle.EV && kind != VehicleKind.EV -> CompatFinding.WrongVehicle(wanted)
        wanted == LibraryVehicle.PHEV && kind != VehicleKind.HYBRID -> CompatFinding.WrongVehicle(wanted)
        else -> null
    }

    private fun sensors(rule: SharedRule, env: CompatEnv): List<CompatFinding> {
        val params = (rule.triggers + rule.constraints).filter { it.kind == SENSOR_KIND }.map { it.param }.distinct()
        if (params.isEmpty()) return emptyList()
        if (!env.hasCarData) return listOf(CompatFinding.NoCarData)
        return params.filter { env.paramValue(it) == null }.map { CompatFinding.NoSensor(it) }
    }

    private fun apps(needs: List<String>, env: CompatEnv): List<CompatFinding> = needs.mapNotNull { line ->
        val (name, pkg) = APPS.entries.firstOrNull { line.startsWith(it.key) } ?: return@mapNotNull null
        val min = line.removePrefix(name).trim()
        val have = env.installedVersion(pkg)
        when {
            have == null -> CompatFinding.AppMissing(name)
            min.isNotEmpty() && !isVersionAtLeast(have, min) -> CompatFinding.AppOld(name, have, min)
            else -> null
        }
    }
}
