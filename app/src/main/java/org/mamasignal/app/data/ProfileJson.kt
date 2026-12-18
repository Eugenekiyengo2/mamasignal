package org.mamasignal.app.data

import org.json.JSONArray
import org.json.JSONObject
import org.mamasignal.core.BloodGroup
import org.mamasignal.core.Condition
import org.mamasignal.core.DecisionMaker
import org.mamasignal.core.Language
import org.mamasignal.core.MotherProfile
import org.mamasignal.core.PastProblem
import org.mamasignal.core.Relationship
import org.mamasignal.core.Savings
import org.mamasignal.core.Transport

/** Turns a MotherProfile into JSON for the phone database and the server, and back. Unknown or bad values are dropped. */
object ProfileJson {
    fun encode(p: MotherProfile): JSONObject = JSONObject().apply {
        // Named "opt", not "put": a local "put" would call itself forever instead of JSONObject.put (the 0.7.1 crash).
        fun opt(k: String, v: Any?) { if (v != null && v != "") this@apply.put(k, v) }
        opt("kinName", p.kinName); opt("kinRelationship", p.kinRelationship?.name); opt("kinPhone", p.kinPhone)
        opt("decisionMaker", p.decisionMaker?.name); opt("decisionMakerName", p.decisionMakerName); opt("decisionMakerPhone", p.decisionMakerPhone)
        opt("landmark", p.landmark); opt("latitude", p.latitude); opt("longitude", p.longitude); opt("locationAccuracyM", p.locationAccuracyM)
        opt("plannedFacilityId", p.plannedFacilityId); opt("transport", p.transport?.name); opt("transportPhone", p.transportPhone)
        opt("savings", p.savings?.name); opt("companionName", p.companionName); opt("companionPhone", p.companionPhone)
        opt("gravida", p.gravida); opt("parity", p.parity)
        if (p.pastProblemsAnswered) opt("pastProblems", JSONArray(p.pastProblems.map { it.name }))
        opt("lmp", p.lmp); opt("heightCm", p.heightCm); opt("weightKg", p.weightKg); opt("muacMm", p.muacMm)
        if (p.conditionsAnswered) opt("conditions", JSONArray(p.conditions.map { it.name }))
        opt("bloodGroup", p.bloodGroup?.name); opt("hbGdl", p.hbGdl); opt("ancNumber", p.ancNumber); opt("ancClinic", p.ancClinic)
        opt("language", p.language?.code)
    }

    fun encodeString(p: MotherProfile): String = encode(p).toString()

    fun decode(text: String?): MotherProfile {
        if (text.isNullOrBlank()) return MotherProfile()
        val o = runCatching { JSONObject(text) }.getOrNull() ?: return MotherProfile()
        fun s(k: String) = if (o.has(k) && !o.isNull(k)) o.optString(k).ifBlank { null } else null
        fun i(k: String) = if (o.has(k) && !o.isNull(k)) o.optInt(k) else null
        fun l(k: String) = if (o.has(k) && !o.isNull(k)) o.optLong(k) else null
        fun d(k: String) = if (o.has(k) && !o.isNull(k)) o.optDouble(k).takeIf { !it.isNaN() } else null
        fun <E : Enum<E>> e(k: String, all: Array<E>) = s(k)?.let { n -> all.firstOrNull { it.name == n } }
        fun <E : Enum<E>> set(k: String, all: Array<E>): Set<E>? = o.optJSONArray(k)?.let { a ->
            (0 until a.length()).mapNotNull { idx -> all.firstOrNull { it.name == a.optString(idx) } }.toSet()
        }
        val past = set("pastProblems", PastProblem.entries.toTypedArray())
        val cond = set("conditions", Condition.entries.toTypedArray())
        return MotherProfile(
            kinName = s("kinName"), kinRelationship = e("kinRelationship", Relationship.entries.toTypedArray()), kinPhone = s("kinPhone"),
            decisionMaker = e("decisionMaker", DecisionMaker.entries.toTypedArray()), decisionMakerName = s("decisionMakerName"),
            decisionMakerPhone = s("decisionMakerPhone"),
            landmark = s("landmark"), latitude = d("latitude"), longitude = d("longitude"), locationAccuracyM = i("locationAccuracyM"),
            plannedFacilityId = s("plannedFacilityId"), transport = e("transport", Transport.entries.toTypedArray()),
            transportPhone = s("transportPhone"), savings = e("savings", Savings.entries.toTypedArray()),
            companionName = s("companionName"), companionPhone = s("companionPhone"),
            gravida = i("gravida"), parity = i("parity"), pastProblems = past ?: emptySet(), pastProblemsAnswered = past != null,
            lmp = l("lmp"), heightCm = i("heightCm"), weightKg = d("weightKg"), muacMm = i("muacMm"),
            conditions = cond ?: emptySet(), conditionsAnswered = cond != null,
            bloodGroup = e("bloodGroup", BloodGroup.entries.toTypedArray()), hbGdl = d("hbGdl"),
            ancNumber = s("ancNumber"), ancClinic = s("ancClinic"),
            language = s("language")?.let { c -> Language.entries.firstOrNull { it.code == c } },
        )
    }
}
