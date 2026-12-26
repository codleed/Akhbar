package com.example.core.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    val userId: String = "",
    val displayName: String? = null,
    val appLanguage: String = "ENGLISH",
    val readingPreset: String = "STANDARD",
    val darkMode: Boolean = false,
    val defaultReaderTheme: String = "LIGHT",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudStarredEdition(
    val editionDate: String = "",
    val displayDate: String = "",
    val title: String = "",
    val lastPage: Long = 0L,
    val pageCount: Long = 0L,
    val starred: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudBookmark(
    @DocumentId val id: String = "",
    val docKey: String = "",
    val pageNumber: Long = 0L,
    val label: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
