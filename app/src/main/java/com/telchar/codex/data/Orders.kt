package com.telchar.codex.data

import java.time.LocalDate

/** A commission: who it is for, what it is, when it is due and what has been paid. */
data class Order(
    val id: Long,
    val client: String,
    val piece: String,
    val due: String = "",          // ISO date, or blank if there is no date
    val quote: Double = 0.0,
    val paid: Double = 0.0,
    val status: Int = 0,           // index into Orders.STATUS
    val contact: String = "",
    val notes: String = "",
)

object Orders {
    val STATUS = listOf("Enquiry", "Quoted", "Deposit paid", "At the bench", "Ready", "Collected")
    const val DONE = 5

    fun open(list: List<Order>) = list.filter { it.status < DONE }

    fun dueDate(o: Order): LocalDate? = runCatching { LocalDate.parse(o.due) }.getOrNull()

    /** Days until it is due: negative when late, null with no date. */
    fun daysLeft(o: Order, today: LocalDate): Long? = dueDate(o)?.let { it.toEpochDay() - today.toEpochDay() }

    fun owed(o: Order) = (o.quote - o.paid).coerceAtLeast(0.0)

    /** Open orders in the order to work on them: late first, then by due date, then undated. */
    fun queue(list: List<Order>, today: LocalDate) =
        open(list).sortedWith(compareBy<Order>({ daysLeft(it, today) ?: Long.MAX_VALUE }, { it.client.lowercase() }))

    fun dueWithin(list: List<Order>, days: Long, today: LocalDate) = open(list).filter { o -> daysLeft(o, today)?.let { it <= days } == true }

    fun outstanding(list: List<Order>) = list.filter { it.status < DONE }.sumOf { owed(it) }

    fun dueLabel(o: Order, today: LocalDate): String = when (val d = daysLeft(o, today)) {
        null -> "No date"
        in Long.MIN_VALUE..-2 -> "${-d} days late"
        -1L -> "1 day late"
        0L -> "Due today"
        1L -> "Due tomorrow"
        else -> "Due in $d days"
    }

    /** The reminder to show today: late work and anything due today or tomorrow, or null if nothing is. */
    fun reminder(list: List<Order>, today: LocalDate): String? {
        val hits = queue(list, today).filter { o -> daysLeft(o, today)?.let { it <= 1 } == true }
        if (hits.isEmpty()) return null
        return hits.joinToString("\n") { "${it.piece.ifBlank { "Commission" }} for ${it.client.ifBlank { "a client" }}: ${dueLabel(it, today).lowercase()}" }
    }

    private fun money(d: Double) = String.format(java.util.Locale.ROOT, "%.2f", d)

    private fun cell(v: String) = if (v.any { it == ',' || it == '"' || it == '\n' }) "\"" + v.replace("\"", "\"\"") + "\"" else v

    /** A spreadsheet-ready list of every commission, for the books. */
    fun csv(list: List<Order>): String =
        (listOf("Client,Piece,Due,Stage,Quote,Paid,Owed,Contact,Notes") + list.sortedBy { it.due }.map { o ->
            listOf(o.client, o.piece, o.due, STATUS[o.status.coerceIn(0, DONE)], money(o.quote), money(o.paid), money(owed(o)), o.contact, o.notes)
                .joinToString(",") { cell(it) }
        }).joinToString("\n")
}
