package com.bydmate.app.fork.air

import android.content.Context
import android.util.Log
import com.bydmate.app.R
import com.bydmate.app.data.automation.RuleInserts
import com.bydmate.app.data.local.dao.RuleDao
import com.bydmate.app.data.local.entity.ActionDef
import com.bydmate.app.data.local.entity.RuleEntity
import com.bydmate.app.data.local.entity.TriggerDef
import com.bydmate.app.demo.DemoMode
import com.bydmate.app.ui.automation.TriggerParamOption

/** The automation's PM2.5 conditions, appended to the author's TRIGGER_PARAMS (one fork line). fork-local. */
val AIR_TRIGGER_PARAMS = listOf(
    TriggerParamOption(
        AirNow.PARAM_OUT, "车外PM2.5", R.string.fork_auto_param_pm25_out, R.string.auto_cat_climate, R.string.fork_auto_unit_ugm3,
    ),
    TriggerParamOption(
        AirNow.PARAM_IN, "车内PM2.5", R.string.fork_auto_param_pm25_in, R.string.auto_cat_climate, R.string.fork_auto_unit_ugm3,
    ),
)

/**
 * Two disabled starter rules for the outside air (US AQI bounds, AqiGrade): above 55 µg/m³ (unhealthy for sensitive
 * groups and worse) — recirculation and the windows shut; below 35 (moderate and better) while on recirculation —
 * fresh air again. Added once, on a car whose outside sensor has answered, if both fit under the rule limit.
 */
object AirRuleTemplates {
    private const val PREFS = "bydmate_air"
    private const val PREFS_DEMO = "bydmate_air_demo"
    private const val KEY_DONE = "rule_templates_inserted"
    const val DIRTY_ABOVE = 55
    const val CLEAN_BELOW = 35

    suspend fun insertOnce(context: Context, ruleDao: RuleDao, lang: String, maxRules: Int) {
        AirTrackSettings.load(context)
        if (!AirTrackSettings.sensorSeen.value) return // no sensor (yet): ask again next time
        val prefs = context.getSharedPreferences(if (DemoMode.isOn(context)) PREFS_DEMO else PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_DONE, false)) return
        val ids = RuleInserts.insertAllWithinLimit(ruleDao, templates(lang), maxRules)
        Log.i("AirRuleTemplates", "pm2.5 templates: added=${ids != null} (limit $maxRules rules)")
        prefs.edit().putBoolean(KEY_DONE, true).apply()
    }

    fun templates(lang: String): List<RuleEntity> = listOf(
        RuleEntity(
            name = t(lang, "Грязный воздух снаружи", "Dirty air outside", "车外空气污染", "Ar sujo lá fora",
                "Brudne powietrze na zewnątrz", "Бруднае паветра звонку", "Aire sucio fuera"),
            enabled = false,
            triggerLogic = "AND",
            triggers = TriggerDef.listToJson(listOf(
                TriggerDef(AirNow.PARAM_OUT, "车外PM2.5", ">", "$DIRTY_ABOVE", "PM2.5 ${out(lang)} > $DIRTY_ABOVE µg/m³"),
            )),
            actions = ActionDef.listToJson(listOf(
                ActionDef("内循环", t(lang, "Рециркуляция", "Recirculation", "内循环", "Recirculação",
                    "Obieg wewnętrzny", "Рэцыркуляцыя", "Recirculación")),
                ActionDef("车窗关闭", t(lang, "Закрыть все окна", "Close All Windows", "关闭所有车窗", "Fechar todas as janelas",
                    "Zamknij wszystkie okna", "Зачыніць усе вокны", "Cerrar todas las ventanas")),
            )),
            cooldownSeconds = 600,
        ),
        RuleEntity(
            name = t(lang, "Чистый воздух снаружи", "Clean air outside", "车外空气清新", "Ar limpo lá fora",
                "Czyste powietrze na zewnątrz", "Чыстае паветра звонку", "Aire limpio fuera"),
            enabled = false,
            triggerLogic = "AND",
            triggers = TriggerDef.listToJson(listOf(
                TriggerDef(AirNow.PARAM_OUT, "车外PM2.5", "<", "$CLEAN_BELOW", "PM2.5 ${out(lang)} < $CLEAN_BELOW µg/m³"),
                TriggerDef("ACCirc", "空调循环方式", "==", "1", t(lang, "Рециркуляция включена", "Recirculation on",
                    "内循环开启", "Recirculação ligada", "Obieg wewnętrzny włączony", "Рэцыркуляцыя ўключана",
                    "Recirculación activada")),
            )),
            actions = ActionDef.listToJson(listOf(
                ActionDef("外循环", t(lang, "Внешний воздух", "Fresh Air", "外循环", "Ar externo",
                    "Powietrze z zewnątrz", "Знешняе паветра", "Aire exterior")),
            )),
            cooldownSeconds = 600,
        ),
    )

    private fun out(lang: String) =
        t(lang, "снаружи", "outside", "车外", "externo", "na zewnątrz", "звонку", "exterior")

    @Suppress("LongParameterList") // one word per app language
    private fun t(lang: String, ru: String, en: String, zh: String, pt: String, pl: String, be: String, es: String) =
        when (lang) { "en" -> en; "zh" -> zh; "pt" -> pt; "pl" -> pl; "be" -> be; "es" -> es; else -> ru }
}
