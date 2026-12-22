package com.jandrishti.app.navigation

/** String routes for the single-activity Compose app. */
object Routes {
    const val NEARBY = "nearby"
    const val TOILETS = "toilets"
    const val REPORT = "report"
    const val ACTIVITY = "activity"
    const val PROFILE = "profile"
    const val SIGN_IN = "signin"
    const val REPORT_DETAIL = "report/{reportId}"
    const val SUBMITTED = "submitted/{trackingCode}?reportId={reportId}"

    fun reportDetail(reportId: String): String = "report/$reportId"

    fun submitted(trackingCode: String, reportId: String?): String =
        "submitted/$trackingCode" + (reportId?.let { "?reportId=$it" } ?: "")

    val bottomBarRoutes: Set<String> = setOf(NEARBY, TOILETS, REPORT, ACTIVITY, PROFILE)
}
