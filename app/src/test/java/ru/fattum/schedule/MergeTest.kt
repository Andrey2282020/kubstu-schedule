package ru.fattum.schedule

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test
import ru.fattum.schedule.core.*

class MergeTest {
    private val d = LocalDate.of(2026, 12, 7)
    private fun item(teacher: String, status: Attendance = Attendance.NONE, subject: String = "Физика", type: String = "лаб") =
        DayEntry(DayItem(d, 2, "10:00", "11:30", subject, type, teacher, "к$teacher", status, "", true), emptyList())

    @Test fun mergesSameSubjectAndType() {
        val merged = mergeEntries(listOf(item("А"), item("Б"), item("В", subject = "Химия")), emptyList())
        assertEquals(2, merged.size)
        assertEquals(listOf("Б"), merged[0].others.map { it.item.teacher })
    }

    @Test fun markedOneIsMain() {
        val merged = mergeEntries(listOf(item("А"), item("Б", Attendance.PRESENT)), emptyList())
        assertEquals("Б", merged.single().item.teacher)
    }

    @Test fun historyPicksOwnTeacher() {
        val past = StoredLesson(d.minusDays(7), 2, "10:00", "11:30", "Физика", "лаб", "Б", "", Attendance.PRESENT, "")
        assertEquals("Б", mergeEntries(listOf(item("А"), item("Б")), listOf(past)).single().item.teacher)
    }

    @Test fun chooseSwapsMain() {
        val merged = mergeEntries(listOf(item("А"), item("Б")), emptyList()).single()
        val swapped = chooseTeacher(merged, "Б")
        assertEquals("Б", swapped.item.teacher)
        assertEquals(listOf("А"), swapped.others.map { it.item.teacher })
    }

    @Test fun groupSimilarKeepsOrder() {
        val groups = groupSimilar(listOf(item("А").item, item("Б").item, item("В", subject = "Химия").item))
        assertEquals(listOf(2, 1), groups.map { it.size })
    }
}
