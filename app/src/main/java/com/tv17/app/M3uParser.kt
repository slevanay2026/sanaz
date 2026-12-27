package com.tv17.app

import java.util.regex.Pattern

object M3uParser {

    private val LOGO_PATTERN = Pattern.compile("""tvg-logo="([^"]*)"""")
    private val GROUP_PATTERN = Pattern.compile("""group-title="([^"]*)"""")
    private val REFERRER_ATTR_PATTERN = Pattern.compile("""http-referrer="([^"]*)"""")
    private val UA_ATTR_PATTERN = Pattern.compile("""http-user-agent="([^"]*)"""")
    private val QUALITY_PATTERN = Pattern.compile("""\((1080p|720p|576p|480p|4K|HD|SD|Backup\s*1080p)\)""", Pattern.CASE_INSENSITIVE)

    fun parse(content: String): List<Channel> {
        val result = mutableListOf<Channel>()
        val seenUrls = mutableSetOf<String>()

        var currentExtInf: String? = null
        var currentReferrer = ""
        var currentUserAgent = ""

        val lines = content.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        for (line in lines) {
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    currentExtInf = line
                    currentReferrer = extract(REFERRER_ATTR_PATTERN, line)
                    currentUserAgent = extract(UA_ATTR_PATTERN, line)
                }

                line.startsWith("#EXTVLCOPT:http-referrer=", ignoreCase = true) -> {
                    currentReferrer = line.substringAfter("=").trim()
                }

                line.startsWith("#EXTVLCOPT:http-user-agent=", ignoreCase = true) -> {
                    currentUserAgent = line.substringAfter("=").trim()
                }

                line.startsWith("#") -> {
                    // Ignore other directives
                }

                currentExtInf != null -> {
                    val url = line
                    if ((url.startsWith("http://") || url.startsWith("https://")) && seenUrls.add(url)) {
                        val rawName = currentExtInf.substringAfterLast(",").trim()
                            .replace(Regex("""\[Not 24/7]""", RegexOption.IGNORE_CASE), "")
                            .replace(Regex("""\[Geo-blocked]""", RegexOption.IGNORE_CASE), "")
                            .trim()

                        val qualityMatcher = QUALITY_PATTERN.matcher(rawName)
                        val quality = if (qualityMatcher.find()) {
                            qualityMatcher.group(1)?.trim() ?: "HD"
                        } else {
                            "LIVE"
                        }

                        val displayName = QUALITY_PATTERN.matcher(rawName).replaceAll("")
                            .replace(Regex("""\s{2,}"""), " ")
                            .trim()
                            .ifEmpty { "Channel ${result.size + 1}" }

                        val logoUrl = extract(LOGO_PATTERN, currentExtInf)
                        val rawGroup = extract(GROUP_PATTERN, currentExtInf)
                        val category = normalizeCategory(rawGroup)

                        result.add(
                            Channel(
                                number = result.size + 1,
                                name = displayName,
                                url = url,
                                logoUrl = logoUrl,
                                category = category,
                                quality = quality.uppercase().replace("1080P", "1080p").replace("720P", "720p").replace("576P", "576p").replace("480P", "480p"),
                                referrer = currentReferrer,
                                userAgent = currentUserAgent
                            )
                        )
                    }
                    currentExtInf = null
                    currentReferrer = ""
                    currentUserAgent = ""
                }
            }
        }

        return result
    }

    private fun extract(pattern: Pattern, input: String): String {
        val m = pattern.matcher(input)
        return if (m.find()) m.group(1)?.trim().orEmpty() else ""
    }

    private fun normalizeCategory(raw: String): String {
        val clean = raw.split(";").firstOrNull()?.trim().orEmpty()
        return when {
            clean.isEmpty() || clean.equals("Undefined", ignoreCase = true) -> "General"
            clean.equals("Family", ignoreCase = true) -> "Entertainment"
            else -> clean.replaceFirstChar { it.uppercase() }
        }
    }
}
