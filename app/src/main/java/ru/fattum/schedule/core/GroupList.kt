package ru.fattum.schedule.core

/** Названия групп из выпадающего списка «Выберите группу» на странице расписания вуза. */
fun parseGroups(html: String): List<String> {
    val start = html.indexOf("id=\"nal_select_gr\"")
    if (start < 0) return emptyList()
    val end = html.indexOf("</select>", start).let { if (it < 0) html.length else it }
    return Regex("""<option\s+value="([^"]*)"""").findAll(html.substring(start, end))
        .map { it.groupValues[1].replace("&amp;", "&").replace("&quot;", "\"").trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .toList()
}

/** Группы, в названии которых есть введённый текст (без учёта регистра). Пустой запрос показывает последние группы. */
fun filterGroups(groups: List<String>, query: String, limit: Int = 60): List<String> {
    val q = query.trim().uppercase()
    return if (q.isEmpty()) groups.takeLast(limit).reversed() else groups.filter { it.uppercase().contains(q) }.take(limit)
}
