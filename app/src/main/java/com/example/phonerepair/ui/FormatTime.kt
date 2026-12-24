package com.example.phonerepair.ui

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val fetchedAtFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
    .withZone(ZoneId.systemDefault())

fun formatFetchedAt(millis: Long): String = fetchedAtFormatter.format(Instant.ofEpochMilli(millis))
