package com.example.rafiqalquran.data.repository

import com.example.rafiqalquran.data.DataError

internal fun invalidSource(contentSourceId: String): DataError.Validation? =
    if (contentSourceId.isBlank()) {
        DataError.Validation("contentSourceId must not be blank")
    } else {
        null
    }

internal fun invalidLocation(locationType: String, locationId: String): DataError.Validation? =
    when {
        locationType.isBlank() -> DataError.Validation("locationType must not be blank")
        locationId.isBlank() -> DataError.Validation("locationId must not be blank")
        else -> null
    }

internal fun invalidTarget(targetType: String, targetId: String): DataError.Validation? =
    when {
        targetType.isBlank() -> DataError.Validation("targetType must not be blank")
        targetId.isBlank() -> DataError.Validation("targetId must not be blank")
        else -> null
    }

internal fun invalidTimestamp(timestamp: Long): DataError.Validation? =
    if (timestamp <= 0) {
        DataError.Validation("timestamp must be a positive epoch value")
    } else {
        null
    }
