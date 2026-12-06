package ru.fattum.schedule.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ответ API расписания вуза: https://elkaf.kubstu.ru/api/timetable/ofo */
@Serializable
data class ApiResponse(
    val isok: Boolean = false,
    val data: List<ApiLesson> = emptyList(),
    @SerialName("error_message") val errorMessage: String? = null,
)

@Serializable
data class ApiLesson(
    val gr: String = "",
    @SerialName("graph_aud") val graph: ApiRange,
    val nedtype: ApiNed,
    val dayofweek: ApiDay,
    val pair: Int,
    val kindofnagr: ApiKind,
    val disc: ApiDisc,
    @SerialName("ned_from") val weekFrom: Int = 1,
    @SerialName("ned_to") val weekTo: Int = 99,
    @SerialName("persent_of_gr") val percentOfGroup: Int = 100,
    val ispotok: Boolean = false,
    val classroom: String? = null,
    val isdistant: Boolean = false,
    val teacher: String? = null,
    val comment: String? = null,
)

@Serializable data class ApiRange(val datestart: String, val dateend: String)
@Serializable data class ApiNed(@SerialName("nedtype_id") val id: Int)
@Serializable data class ApiDay(@SerialName("dayofweek_id") val id: Int)
@Serializable data class ApiKind(@SerialName("kindofnagr_name") val name: String = "")
@Serializable data class ApiDisc(@SerialName("disc_name") val name: String = "")

/** Ответ API экзаменов: https://elkaf.kubstu.ru/api/timetable/exam */
@Serializable
data class ApiExamResponse(
    val isok: Boolean = false,
    val data: List<ApiExam> = emptyList(),
    @SerialName("error_message") val errorMessage: String? = null,
)

@Serializable
data class ApiExam(
    @SerialName("date_sd") val date: String = "",
    @SerialName("time_sd") val time: String = "",
    val disc: ApiDisc = ApiDisc(),
    val teacher: String? = null,
    val classroom: String? = null,
)
