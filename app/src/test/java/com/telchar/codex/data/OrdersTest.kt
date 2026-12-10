package com.telchar.codex.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class OrdersTest {
    private val today = LocalDate.parse("2026-12-10")
    private val list = listOf(
        Order(1, "Ana", "Signet", "2026-12-20", 400.0, 100.0, 3),
        Order(2, "Ben", "Studs", "2026-12-08", 120.0, 120.0, 4),
        Order(3, "Cat", "Pendant", "", 250.0, 0.0, 1),
        Order(4, "Dan", "Band", "2026-12-01", 300.0, 300.0, Orders.DONE),
        Order(5, "Eve", "Bangle", "2026-12-11", 180.0, 50.0, 2),
    )

    @Test fun queueIsLateFirstThenByDateThenUndated() = assertEquals(listOf(2L, 5L, 1L, 3L), Orders.queue(list, today).map { it.id })

    @Test fun outstandingIgnoresCollectedWork() = assertEquals(300.0 + 250.0 + 130.0, Orders.outstanding(list), 1e-9)

    @Test fun dueThisWeek() = assertEquals(listOf(2L, 5L), Orders.dueWithin(list, 7, today).map { it.id })

    @Test fun labels() {
        assertEquals("2 days late", Orders.dueLabel(list[1], today))
        assertEquals("Due tomorrow", Orders.dueLabel(list[4], today))
        assertEquals("Due in 10 days", Orders.dueLabel(list[0], today))
        assertEquals("No date", Orders.dueLabel(list[2], today))
    }

    @Test fun overpaidOwesNothing() = assertEquals(0.0, Orders.owed(Order(9, "x", "y", quote = 10.0, paid = 20.0)), 0.0)

    @Test fun reminderListsLateAndTomorrow() =
        assertEquals("Studs for Ben: 2 days late\nBangle for Eve: due tomorrow", Orders.reminder(list, today))

    @Test fun noReminderWhenNothingIsClose() = assertEquals(null, Orders.reminder(list.take(1), today))

    @Test fun csvQuotesAwkwardCells() {
        val csv = Orders.csv(listOf(Order(1, "Smith, Ana", "Ring \"Rose\"", "2026-12-20", 400.0, 100.0, 3, notes = "size N\nyellow")))
        assertEquals("Client,Piece,Due,Stage,Quote,Paid,Owed,Contact,Notes\n\"Smith, Ana\",\"Ring \"\"Rose\"\"\",2026-12-20,At the bench,400.00,100.00,300.00,,\"size N\nyellow\"", csv)
    }
}
