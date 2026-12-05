package com.ruizlenato.karabau.data.remote

internal fun bookmarkTitle(title: String?, contentTitle: String?): String? =
    title?.takeIf { it.isNotBlank() } ?: contentTitle?.takeIf { it.isNotBlank() }
