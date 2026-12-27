package com.navidabbasian.kibord.protocol

import com.navidabbasian.kibord.protocol.Bank.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import java.util.UUID

enum class Bank(val game: String, val file: String, val prompt: String, val grouped: Boolean = false) {
    DOR("dor","words.json","کلمه یا عبارت",true),
    GANDEGOO("gandegoo","gandegoo.json","سؤال",true),
    FOREHEAD("forehead","forehead.json","کلمه یا شخصیت",true),
    SEDA("sedasazi","sedasazi.json","صدایی برای اجرا",true),
    TABOO("taboo","taboo.json","کلمهٔ اصلی"),
    SPY("spy","spy.json","مکان"),
    PAIR("nofoozi","nofoozi.json","کلمهٔ شهروند"),
    CODE("esm_ramz","esmramz.json","کلمه"),
    PROVERB("proverb","proverbs.json","ضرب‌المثل کامل"),
    TOPIC("esm_famil_sorati","esmfamilsorati.json","موضوع"),
    FAMILY("esm_famil","esmfamil.json","موضوع"),
    KALAMZ("kalamz","kalamz.json","کلمه یا عبارت"),
    WHO("who_am_i","whoami.json","شخصیت یا اسم");

    fun error(item: BankItem): String? {
        val fields = listOf(item.text) + item.extra
        if (fields.any { it.isBlank() || it != it.trim() || it.length > (if (this == GANDEGOO) 300 else 100) ||
                it.any { c -> c.isISOControl() || c in '\u202A'..'\u202E' } }) return "متن خالی، طولانی یا نامعتبره."
        if (item.title.length > 50 || item.icon.length > 12 || (item.title + item.icon).any { it.isISOControl() })
            return "نام یا نماد دسته رو کوتاه‌تر کن."
        if (grouped != item.group.isNotEmpty() || item.group.length > 80 || item.group == "golden" ||
            (grouped && !item.group.matches(Regex("[a-zA-Z0-9_-]+")))) return "دسته رو انتخاب کن."
        if (item.title.isNotEmpty() && (!grouped || this == SEDA || item.title.isBlank() || !item.group.startsWith("custom-")))
            return "نام دسته معتبر نیست."
        if (fields.distinctBy(::bankKey).size != fields.size) return "کلمه‌ها باید با هم فرق داشته باشن."
        if (this in listOf(FAMILY,KALAMZ,WHO) && item.text.length>30) return "حداکثر ۳۰ حرف بنویس."
        if (this == PROVERB && item.text.split(Regex("\\s+")).size < 3) return "ضرب‌المثل باید حداقل سه کلمه باشه."
        if (this == PAIR && item.extra.size != 1) return "کلمهٔ مشابه رو هم بنویس."
        if (this == TABOO && item.extra.size != 5) return "پنج کلمهٔ ممنوعه وارد کن."
        if (this != TABOO && this != PAIR && item.extra.isNotEmpty()) return "کلمهٔ اضافی معتبر نیست."
        val levels = when(this) {
            GANDEGOO -> listOf(20,40,60)
            SEDA -> listOf(2,4,6)
            DOR -> listOf(1,2,3)
            else -> listOf(0)
        }
        return if (item.level !in levels) "سطح رو انتخاب کن." else null
    }
}

fun bankKey(value: String) = value.trim().lowercase().replace('ي','ی').replace('ك','ک')
    .replace('\u200c',' ').replace(Regex("\\s+")," ")

@Serializable
data class BankItem(val text: String, val extra: List<String> = emptyList(), val level: Int = 0,
    val group: String = "", val title: String = "", val icon: String = "") {
    fun key() = group + "|" + bankKey(text)
}

@Serializable data class PersonalBank(val game:String, val revision:Int, val items:List<BankItem>? = null, val base:List<BankItem>? = null)
@Serializable data class BankProposal(val game: String, val items: List<BankItem>)
@Serializable data class BankReceipt(val status: String)

private fun JsonObject.str(k: String) = get(k)?.jsonPrimitive?.content.orEmpty()

fun Bank.categories(raw: String): Map<String,String> = if (!grouped) emptyMap() else
    Json.parseToJsonElement(raw).jsonArray.map { it.jsonObject }.filter { it.str("id") != "golden" }
        .associate { it.str("id") to it.str("name") }

// Keep the native format of each game's bundled bank, including category metadata.
fun Bank.merge(raw: String, additions: List<BankItem>): String {
    if (additions.isEmpty()) return raw
    val rows = Json.parseToJsonElement(raw).jsonArray.toMutableList()
    if (!grouped) {
        val field = when(this) {
            TOPIC, SPY -> "name"
            PROVERB -> "text"
            else -> "word"
        }
        val known = rows.mapTo(hashSetOf()) { bankKey(it.jsonObject.str(field)) }
        additions.forEach { item ->
            if (known.add(bankKey(item.text))) rows.add(buildJsonObject {
                put(field,item.text)
                when (this@merge) {
                    TOPIC -> put("id","custom-"+UUID.nameUUIDFromBytes(item.text.toByteArray()))
                    PAIR -> put("similar",item.extra.single())
                    TABOO -> put("forbidden",JsonArray(item.extra.map(::JsonPrimitive)))
                    else -> Unit
                }
            })
        }
    } else for ((id,items) in additions.groupBy { it.group }) {
        val index = rows.indexOfFirst { it.jsonObject.str("id")==id }
        val first = items.firstOrNull { it.title.isNotBlank() }
        if (index < 0 && first == null) continue
        val category = rows.getOrNull(index)?.jsonObject ?: run {
            requireNotNull(first)
            buildJsonObject { put("id",id); put("name",first.title); put("emoji",first.icon.ifBlank { "✦" }) }
        }
        val updated = category.toMutableMap()
        for ((key,group) in items.groupBy { when(this) {
            SEDA -> "words"+it.level
            GANDEGOO -> "questions"
            else -> "words"
        } }) {
            val values = category[key]?.jsonArray.orEmpty().toMutableList()
            val known = values.mapTo(hashSetOf()) { bankKey(if (this==SEDA) it.jsonPrimitive.content else it.jsonObject.str("text")) }
            for (item in group) if (known.add(bankKey(item.text))) {
                values.add(if (this==SEDA) JsonPrimitive(item.text) else buildJsonObject {
                    put("text",item.text)
                    if (this@merge == DOR) { put("category",id); put("difficulty",item.level) }
                    if (this@merge == GANDEGOO) put("points",item.level)
                })
            }
            updated[key] = JsonArray(values)
        }
        if (index < 0) rows.add(JsonObject(updated)) else rows[index]=JsonObject(updated)
    }
    return JsonArray(rows).toString()
}
