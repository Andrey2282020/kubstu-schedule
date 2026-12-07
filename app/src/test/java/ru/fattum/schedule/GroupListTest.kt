package ru.fattum.schedule

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.fattum.schedule.core.filterGroups
import ru.fattum.schedule.core.parseGroups

class GroupListTest {
    private val html = """
        <select id="nal_select_fak_id"><option value="">Выберите</option><option value="516">ФИТиК</option></select>
        <select id="nal_select_gr" name="gr">
          <option value="">Выберите группу</option>
          <option value="21-К-АС1">21-К-АС1</option>
          <option value="25-КБ-ИБ4">25-КБ-ИБ4</option>
          <option value="25-КБ-ИБ4">25-КБ-ИБ4</option>
        </select>
        <select id="other"><option value="не группа">x</option></select>
    """

    @Test fun parsesOnlyGroupSelect() {
        assertEquals(listOf("21-К-АС1", "25-КБ-ИБ4"), parseGroups(html))
    }

    @Test fun noSelectMeansEmpty() {
        assertEquals(emptyList<String>(), parseGroups("<html></html>"))
    }

    @Test fun filtersIgnoringCaseAndShowsNewestWhenEmpty() {
        val groups = listOf("21-К-АС1", "25-КБ-ИБ3", "25-КБ-ИБ4")
        assertEquals(listOf("25-КБ-ИБ3", "25-КБ-ИБ4"), filterGroups(groups, " 25-кб "))
        assertEquals(listOf("25-КБ-ИБ4", "25-КБ-ИБ3"), filterGroups(groups, "", limit = 2))
    }
}
