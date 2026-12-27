package com.tv17.app

data class Channel(
    val number: Int,
    val name: String,
    val url: String,
    val logoUrl: String = "",
    val category: String = "General",
    val quality: String = "HD",
    val referrer: String = "",
    val userAgent: String = ""
) {
    val monogram: String
        get() {
            val cleaned = name.trim()
            if (cleaned.isEmpty()) return "17"
            val parts = cleaned.split(" ").filter { it.isNotEmpty() }
            return if (parts.size >= 2 && parts[0].length >= 1 && parts[1].length >= 1) {
                (parts[0].first().toString() + parts[1].first().toString()).uppercase()
            } else {
                cleaned.take(2).uppercase()
            }
        }
}
