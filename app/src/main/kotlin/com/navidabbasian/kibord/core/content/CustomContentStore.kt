package com.navidabbasian.kibord.core.content

import android.content.Context
import androidx.core.content.edit
import com.navidabbasian.kibord.core.settings.SettingsRepository
import com.navidabbasian.kibord.games.dor.model.DorWord
import kotlinx.coroutines.flow.first
import com.navidabbasian.kibord.games.dor.model.DorCategory
import com.navidabbasian.kibord.games.gandegoo.model.GgCategory
import com.navidabbasian.kibord.protocol.Bank
import com.navidabbasian.kibord.protocol.BankItem
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Personal entries live outside the replaceable download cache. */
class CustomContentStore(context: Context, private val owner:String?=activeOwner) {
    private val app = context.applicationContext
    private val prefs = context.applicationContext.getSharedPreferences(owner?.let { "kibord_private_$it" } ?: "kibord_custom_content",Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun getJson(gameKey: String) = prefs.getString(gameKey,"").orEmpty()

    fun items(bank: Bank): List<BankItem> = runCatching {
        val current = getJson("items_"+bank.game)
        if (current.isNotBlank()) return json.decodeFromString<List<BankItem>>(current)
        // Read old categories until the first edit. Keep the original data intact.
        when (bank) {
            Bank.DOR -> json.decodeFromString<List<DorCategory>>(getJson("dor_categories").ifEmpty { "[]" })
                .flatMap { cat -> cat.words.map {
                    BankItem(it.text,level=it.difficulty,group=cat.id,title=cat.name,icon=cat.emoji)
                } }
            Bank.GANDEGOO -> json.decodeFromString<List<GgCategory>>(getJson("gandegoo_categories").ifEmpty { "[]" })
                .flatMap { cat -> cat.questions.map {
                    BankItem(it.text,level=it.points,group=cat.id,
                        title=if (cat.id.startsWith("custom-")) cat.name else "",icon=cat.emoji)
                } }
            else -> emptyList()
        }
    }.getOrDefault(emptyList())

    suspend fun importDorWords() {
        if(owner!=null)return
        if (prefs.getBoolean("imported_dor",false)) return
        val old = SettingsRepository(app).dorCustomWordsJson.first()
        val words = runCatching { json.decodeFromString<List<DorWord>>(old) }.getOrDefault(emptyList())
        synchronized(CustomContentStore::class.java) {
            if (prefs.getBoolean("imported_dor",false)) return
            val entries = items(Bank.DOR)
            val converted = words.map { word ->
                val cat = entries.find { it.group==word.category }
                BankItem(word.text,level=word.difficulty,group=word.category,
                    title=cat?.title.orEmpty(),icon=cat?.icon.orEmpty())
            }
            if (converted.isNotEmpty()) save(Bank.DOR,(entries+converted).distinctBy { it.key() })
            prefs.edit { putBoolean("imported_dor",true) }
        }
    }

    fun save(bank: Bank, items: List<BankItem>) {
        prefs.edit { putString("items_"+bank.game,json.encodeToString(items)) }
    }

    companion object {
        @Volatile var activeOwner:String?=null
        const val PANTOMIME = "pantomime_categories" }
}
