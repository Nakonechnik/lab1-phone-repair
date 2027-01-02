package com.example.phonerepair.ui

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val fetchedAtFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
    .withZone(ZoneId.systemDefault())

fun formatFetchedAt(millis: Long): String = fetchedAtFormatter.format(Instant.ofEpochMilli(millis))

fun formatRelativeTime(
    then: Long,
    now: Long,
    zone: ZoneId = ZoneId.systemDefault()
): String {
    val delta = (now - then).coerceAtLeast(0)
    if (delta < 60_000) return "только что"
    val minutes = delta / 60_000
    if (minutes < 60) return "$minutes мин назад"
    val thenDate = Instant.ofEpochMilli(then).atZone(zone).toLocalDate()
    val nowDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    if (thenDate == nowDate) return "${delta / 3_600_000} ч назад"
    if (thenDate == nowDate.minusDays(1)) return "вчера"
    return formatFetchedAt(then)
}
