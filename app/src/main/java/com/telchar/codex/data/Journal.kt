package com.telchar.codex.data

import android.content.Context
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** A piece the smith made, logged at the bench. */
data class Piece(
    val id: Long,
    val title: String,
    val date: String,             // ISO date, e.g. 2026-12-10
    val metal: String = "",
    val grams: Double = 0.0,
    val hours: Double = 0.0,
    val techniques: List<String> = emptyList(),
    val notes: String = "",
    val photos: List<String> = emptyList(),   // file names in the app's photo folder
)

/**
 * The bench journal: your own notes on each technique, a log of finished pieces, what you looked at
 * recently and the days you practised. Kept on the phone, and exportable as one JSON file.
 */
class JournalStore(context: Context) {
    private val app = context.applicationContext
    private val prefs = context.getSharedPreferences("telchar_journal", Context.MODE_PRIVATE)

    private val _notes = mutableStateOf(readNotes())
    val notes: State<Map<String, String>> = _notes

    private val _pieces = mutableStateOf(readPieces())
    val pieces: State<List<Piece>> = _pieces

    private val _recent = mutableStateOf(prefs.getString("recent", "")!!.split(',').filter { it.isNotBlank() })
    val recent: State<List<String>> = _recent

    private val _days = mutableStateOf(prefs.getStringSet("days", emptySet())!!.toSet())
    /** ISO dates on which something was practised: a step ticked, a quiz played, a piece logged. */
    val days: State<Set<String>> = _days

    private val _best = mutableStateOf(prefs.getInt("quizBest", 0))
    val quizBest: State<Int> = _best

    private val _cards = mutableStateOf(Leitner.decode(prefs.getString("cards", "")!!))
    /** Glossary flashcards: which box each term sits in. */
    val cards: State<Map<String, Card>> = _cards

    fun gradeCard(term: String, knew: Boolean, today: Long = LocalDate.now().toEpochDay()) {
        _cards.value = _cards.value + (term to Leitner.grade(_cards.value[term], knew, today))
        prefs.edit().putString("cards", Leitner.encode(_cards.value)).apply()
        practised()
    }

    private val _stock = mutableStateOf(runCatching { Backup.stockFrom(JSONArray(prefs.getString("stock", "[]")!!)) }.getOrDefault(emptyList()))
    /** Bench stock: tools and consumables, with reorder levels. */
    val stock: State<List<StockItem>> = _stock

    fun saveStock(i: StockItem) { _stock.value = _stock.value.filterNot { it.id == i.id } + i; writeStock() }
    fun deleteStock(id: Long) { _stock.value = _stock.value.filterNot { it.id == id }; writeStock() }
    fun addStarters() { _stock.value = _stock.value + Stock.missingStarters(_stock.value, System.currentTimeMillis()); writeStock() }
    private fun writeStock() { prefs.edit().putString("stock", Backup.stockTo(_stock.value).toString()).apply() }

    private val _orders = mutableStateOf(runCatching { Backup.ordersFrom(JSONArray(prefs.getString("orders", "[]")!!)) }.getOrDefault(emptyList()))
    /** Commissions: who they are for, when they are due, what is paid. */
    val orders: State<List<Order>> = _orders

    fun saveOrder(o: Order) { _orders.value = _orders.value.filterNot { it.id == o.id } + o; writeOrders() }
    fun deleteOrder(id: Long) { _orders.value = _orders.value.filterNot { it.id == id }; writeOrders() }
    private fun writeOrders() { prefs.edit().putString("orders", Backup.ordersTo(_orders.value).toString()).apply() }

    fun note(techniqueId: String) = _notes.value[techniqueId].orEmpty()

    fun setNote(techniqueId: String, text: String) {
        _notes.value = if (text.isBlank()) _notes.value - techniqueId else _notes.value + (techniqueId to text)
        prefs.edit().putString("notes", JSONObject(_notes.value).toString()).apply()
    }

    fun savePiece(p: Piece) {
        val list = _pieces.value.filterNot { it.id == p.id } + p
        _pieces.value = list.sortedByDescending { it.date }
        writePieces(); practised()
    }

    fun deletePiece(id: Long) {
        _pieces.value.firstOrNull { it.id == id }?.photos?.forEach { Photos.delete(app, it) }
        _pieces.value = _pieces.value.filterNot { it.id == id }; writePieces()
    }

    fun viewed(techniqueId: String) {
        val r = (listOf(techniqueId) + _recent.value.filter { it != techniqueId }).take(8)
        if (r == _recent.value) return
        _recent.value = r; prefs.edit().putString("recent", r.joinToString(",")).apply()
    }

    fun practised(day: LocalDate = LocalDate.now()) {
        val d = day.toString(); if (d in _days.value) return
        _days.value = _days.value + d; prefs.edit().putStringSet("days", _days.value).apply()
    }

    fun quizScore(score: Int) {
        practised()
        if (score > _best.value) { _best.value = score; prefs.edit().putInt("quizBest", score).apply() }
    }

    /** Days in a row, ending today or yesterday, with some practice logged. */
    fun streak(today: LocalDate = LocalDate.now()): Int = Streaks.count(_days.value, today)

    // ---------- storage ----------
    private fun readNotes(): Map<String, String> = runCatching {
        val o = JSONObject(prefs.getString("notes", "{}")!!); o.keys().asSequence().associateWith { o.getString(it) }
    }.getOrDefault(emptyMap())

    private fun readPieces(): List<Piece> = runCatching { Backup.piecesFrom(JSONArray(prefs.getString("pieces", "[]")!!)) }.getOrDefault(emptyList())

    private fun writePieces() { prefs.edit().putString("pieces", Backup.piecesTo(_pieces.value).toString()).apply() }

    /** Everything in the journal and the progress store, as one file to keep or move to a new phone. */
    fun export(progress: ProgressStore): String = JSONObject()
        .put("app", "Telchar").put("version", 1).put("exported", LocalDate.now().toString())
        .put("mastered", JSONArray(progress.mastered.value.sorted()))
        .put("marked", JSONArray(progress.marked.value.sorted()))
        .put("steps", JSONArray(progress.stepChecks.value.sorted()))
        .put("notes", JSONObject(_notes.value))
        .put("pieces", Backup.piecesTo(_pieces.value))
        .put("days", JSONArray(_days.value.sorted()))
        .put("quizBest", _best.value)
        .put("cards", Leitner.encode(_cards.value))
        .put("stock", Backup.stockTo(_stock.value))
        .put("orders", Backup.ordersTo(_orders.value))
        .toString(2)

    /** Merges a backup into what is here: nothing already on the phone is lost. Returns what came in. */
    fun import(json: String, progress: ProgressStore): String {
        val o = JSONObject(json)
        require(o.optString("app") == "Telchar") { "This isn't a Telchar backup." }
        fun strings(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
        val m = strings("mastered"); val mk = strings("marked"); val st = strings("steps")
        progress.addAll(m, mk, st)
        val n = o.optJSONObject("notes")
        n?.keys()?.forEach { k -> if (note(k).isBlank()) setNote(k, n.getString(k)) }
        val ps = o.optJSONArray("pieces")?.let { Backup.piecesFrom(it) } ?: emptyList()
        val have = _pieces.value.map { it.id }.toSet()
        ps.filter { it.id !in have }.forEach { savePiece(it) }
        _days.value = _days.value + strings("days"); prefs.edit().putStringSet("days", _days.value).apply()
        if (o.optInt("quizBest") > _best.value) { _best.value = o.optInt("quizBest"); prefs.edit().putInt("quizBest", _best.value).apply() }
        val inCards = Leitner.decode(o.optString("cards"))
        if (inCards.isNotEmpty()) {
            _cards.value = inCards.filterKeys { it !in _cards.value } + _cards.value
            prefs.edit().putString("cards", Leitner.encode(_cards.value)).apply()
        }
        val inStock = o.optJSONArray("stock")?.let { Backup.stockFrom(it) } ?: emptyList()
        val haveStock = _stock.value.map { it.id }.toSet()
        if (inStock.any { it.id !in haveStock }) { _stock.value = _stock.value + inStock.filter { it.id !in haveStock }; writeStock() }
        val inOrders = o.optJSONArray("orders")?.let { Backup.ordersFrom(it) } ?: emptyList()
        val haveOrders = _orders.value.map { it.id }.toSet()
        if (inOrders.any { it.id !in haveOrders }) { _orders.value = _orders.value + inOrders.filter { it.id !in haveOrders }; writeOrders() }
        return "${m.size} mastered, ${ps.size} pieces, ${n?.length() ?: 0} notes"
    }
}

object Backup {
    fun ordersTo(list: List<Order>) = JSONArray(list.map { o ->
        JSONObject().put("id", o.id).put("client", o.client).put("piece", o.piece).put("due", o.due).put("quote", o.quote)
            .put("paid", o.paid).put("status", o.status).put("contact", o.contact).put("notes", o.notes)
    })

    fun ordersFrom(a: JSONArray): List<Order> = (0 until a.length()).map { k ->
        val o = a.getJSONObject(k)
        Order(o.getLong("id"), o.optString("client"), o.optString("piece"), o.optString("due"), o.optDouble("quote", 0.0),
            o.optDouble("paid", 0.0), o.optInt("status"), o.optString("contact"), o.optString("notes"))
    }

    fun stockTo(list: List<StockItem>) = JSONArray(list.map { i ->
        JSONObject().put("id", i.id).put("name", i.name).put("category", i.category).put("qty", i.qty).put("unit", i.unit).put("low", i.low)
    })

    fun stockFrom(a: JSONArray): List<StockItem> = (0 until a.length()).map { k ->
        val o = a.getJSONObject(k)
        StockItem(o.getLong("id"), o.optString("name"), o.optString("category"), o.optDouble("qty", 0.0), o.optString("unit"), o.optDouble("low", 0.0))
    }

    fun piecesTo(list: List<Piece>) = JSONArray(list.map { p ->
        JSONObject().put("id", p.id).put("title", p.title).put("date", p.date).put("metal", p.metal).put("grams", p.grams)
            .put("hours", p.hours).put("techniques", JSONArray(p.techniques)).put("notes", p.notes)
            .put("photos", JSONArray(p.photos))
    })

    fun piecesFrom(a: JSONArray): List<Piece> = (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        Piece(
            o.getLong("id"), o.optString("title"), o.optString("date"), o.optString("metal"), o.optDouble("grams", 0.0),
            o.optDouble("hours", 0.0), o.optJSONArray("techniques")?.let { t -> (0 until t.length()).map { t.getString(it) } } ?: emptyList(), o.optString("notes"),
            o.optJSONArray("photos")?.let { t -> (0 until t.length()).map { t.getString(it) } } ?: emptyList(),
        )
    }
}
