package com.bydmate.app.fork.automation

import android.content.Context
import android.util.Log
import com.bydmate.app.data.automation.RuleInserts
import com.bydmate.app.data.local.dao.RuleDao
import com.bydmate.app.data.local.entity.ActionDef
import com.bydmate.app.data.local.entity.RuleEntity
import com.bydmate.app.data.local.entity.TriggerDef
import com.bydmate.app.demo.DemoMode

/**
 * Two disabled starter rules for the daytime running lights (owner 2026-12-19, tuned 2026-12-20): turn the DRL off
 * after the car has stood in Park for ten minutes ([ParkedFor]), and turn it back on the moment it leaves Park
 * (gear ≠ P). Both start disabled; the off-rule's text asks the driver to enable the pair, because the off-rule
 * alone would leave the DRL off for the drive. The on-rule has no cooldown on purpose: the author's engine skips an
 * edge that lands inside a cooldown, so a 600 s pause there could miss the «left Park» edge and keep the DRL off for
 * the whole trip; a stray extra «on» is harmless, a missed one is not. The DRL command is the author's allowlisted
 * write (打开/关闭日行灯); the «parked minutes» condition is the fork's ([ParkedFor]). Added once, like
 * [com.bydmate.app.fork.air.AirRuleTemplates].
 */
object DrlRuleTemplates {
    private const val PREFS = "bydmate_drl"
    private const val PREFS_DEMO = "bydmate_drl_demo"
    private const val KEY_DONE = "rule_templates_inserted"
    const val PARKED_MIN = 10
    const val OFF_COOLDOWN_S = 600
    const val ON_COOLDOWN_S = 0
    private const val GEAR_PARK = "1"

    suspend fun insertOnce(context: Context, ruleDao: RuleDao, lang: String, maxRules: Int) {
        val prefs = context.getSharedPreferences(if (DemoMode.isOn(context)) PREFS_DEMO else PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_DONE, false)) return
        val ids = RuleInserts.insertAllWithinLimit(ruleDao, templates(lang), maxRules)
        Log.i("DrlRuleTemplates", "DRL templates: added=${ids != null} (limit $maxRules rules)")
        prefs.edit().putBoolean(KEY_DONE, true).apply()
    }

    fun templates(lang: String): List<RuleEntity> = listOf(
        RuleEntity(
            name = t(lang, "ДХО: выключить на стоянке", "DRL: off when parked", "驻车时关闭日行灯", "DRL: desligar estacionado",
                "DRL: wyłącz na postoju", "ДХА: выключыць на стаянцы", "DRL: apagar al estacionar"),
            enabled = false,
            triggerLogic = "AND",
            triggers = TriggerDef.listToJson(listOf(
                TriggerDef(ParkedFor.PARAM, "驻车时长", ">=", "$PARKED_MIN", parkedText(lang)),
            )),
            actions = ActionDef.listToJson(listOf(
                ActionDef("关闭日行灯", t(lang, "Выключить ДХО", "Turn DRL off", "关闭日行灯", "Desligar DRL",
                    "Wyłącz DRL", "Выключыць ДХА", "Apagar DRL")),
            )),
            cooldownSeconds = OFF_COOLDOWN_S,
        ),
        RuleEntity(
            name = t(lang, "ДХО: включить вне стоянки", "DRL: on when not parked", "离开驻车时打开日行灯", "DRL: ligar fora do estacionamento",
                "DRL: włącz poza postojem", "ДХА: уключыць па-за стаянкай", "DRL: encender fuera del estacionamiento"),
            enabled = false,
            triggerLogic = "AND",
            triggers = TriggerDef.listToJson(listOf(
                TriggerDef("Gear", "档位", "!=", GEAR_PARK,
                    t(lang, "Передача ≠ P", "Gear ≠ P", "挡位 ≠ P", "Marcha ≠ P", "Bieg ≠ P", "Перадача ≠ P", "Marcha ≠ P")),
            )),
            actions = ActionDef.listToJson(listOf(
                ActionDef("打开日行灯", t(lang, "Включить ДХО", "Turn DRL on", "打开日行灯", "Ligar DRL",
                    "Włącz DRL", "Уключыць ДХА", "Encender DRL")),
            )),
            cooldownSeconds = ON_COOLDOWN_S,
        ),
    )

    /** The off-rule's condition text, with the «enable the pair» reminder (no separate description field on a rule). */
    private fun parkedText(lang: String): String {
        val cond = t(lang, "Стоим (P) ≥ $PARKED_MIN мин", "Parked (P) ≥ $PARKED_MIN min", "驻车 (P) ≥ $PARKED_MIN 分钟",
            "Parado (P) ≥ $PARKED_MIN min", "Postój (P) ≥ $PARKED_MIN min", "Стаім (P) ≥ $PARKED_MIN хв",
            "Detenido (P) ≥ $PARKED_MIN min")
        val pair = t(lang,
            "включайте в паре со сценарием «ДХО: включить вне стоянки»", "enable together with «DRL: on when not parked»",
            "请与「离开驻车时打开日行灯」一起启用", "ative junto com «DRL: ligar fora do estacionamento»",
            "włącz razem z «DRL: włącz poza postojem»", "уключайце ў пары з «ДХА: уключыць па-за стаянкай»",
            "actívelo junto con «DRL: encender fuera del estacionamiento»")
        return "$cond · $pair"
    }

    @Suppress("LongParameterList") // one name per app language
    private fun t(lang: String, ru: String, en: String, zh: String, pt: String, pl: String, be: String, es: String) =
        when (lang) { "en" -> en; "zh" -> zh; "pt" -> pt; "pl" -> pl; "be" -> be; "es" -> es; else -> ru }
}
