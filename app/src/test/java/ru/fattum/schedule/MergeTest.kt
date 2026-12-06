package ru.fattum.schedule

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test
import ru.fattum.schedule.core.*

class MergeTest {
    private val d = LocalDate.of(2026, 12, 7)
    private fun item(teacher: String, status: Attendance = Attendance.NONE, subject: String = "Физика", type: String = "лаб", note: String = "") =
        DayEntry(DayItem(d, 2, "10:00", "11:30", subject, type, teacher, "к$teacher", status, note, true), emptyList())

    @Test fun mergesSameSubjectAndType() {
        val merged = mergeEntries(listOf(item("А"), item("Б"), item("В", subject = "Химия")))
        assertEquals(2, merged.size)
        assertEquals(listOf("А", "Б"), merged[0].all().map { it.item.teacher })
    }

    @Test fun markedOneIsShownAndNoteIsKept() {
        val merged = mergeEntries(listOf(item("А", note = "задача 5"), item("Б", Attendance.PRESENT))).single()
        assertEquals(Attendance.PRESENT, merged.item.status)
        assertEquals("задача 5", merged.item.note)
    }

    @Test fun differentTypesAreNotMerged() {
        assertEquals(2, mergeEntries(listOf(item("А"), item("Б", type = "лек"))).size)
    }

    @Test fun groupSimilarKeepsOrder() {
        val groups = groupSimilar(listOf(item("А").item, item("Б").item, item("В", subject = "Химия").item))
        assertEquals(listOf(2, 1), groups.map { it.size })
    }

    @Test fun shortensNames() {
        assertEquals("Гаврилов А.И.", shortName("Гаврилов Александр Иванович"))
        assertEquals("Иванов", shortName("Иванов"))
        assertEquals("Петров И.", shortName("Петров Иван"))
    }
}
