// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package webfont

internal val DEFAULT_ALLOWED_WEBFONT_ORIGINS: Set<String> = setOf(
    "https://i02.appmifile.com",
)

private val SCHEME_PREFIX_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun(
    """
        function currentHttpsOriginJs() {
            try {
                if (typeof window !== 'undefined' && window.location && window.location.protocol === 'https:') {
                    return window.location.origin || '';
                }
                return '';
            } catch (e) {
                return '';
            }
        }
    """,
)
private external fun currentHttpsOriginJs(): String

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun(
    """
        function currentPageOriginJs() {
            try {
                if (typeof window !== 'undefined' && window.location && window.location.origin && window.location.origin !== 'null') {
                    return window.location.origin;
                }
                return '';
            } catch (e) {
                return '';
            }
        }
    """,
)
internal external fun currentPageOrigin(): String

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun(
    """
        function parseHttpsUrlJs(rawUrl, baseUrl) {
            try {
                var parsed = baseUrl ? new URL(rawUrl, baseUrl) : new URL(rawUrl);
                if (parsed.protocol !== 'https:') return '';
                if (parsed.username || parsed.password) return '';
                return parsed.origin + '\n' + parsed.href;
            } catch (e) {
                return '';
            }
        }
    """,
)
private external fun parseHttpsUrlJs(rawUrl: String, baseUrl: String): String

internal fun currentHttpsOriginOrNull(): String? = currentHttpsOriginJs().takeIf { it.startsWith("https://") }

internal fun defaultAllowedWebFontOrigins(
    currentHttpsOrigin: String? = currentHttpsOriginOrNull(),
): Set<String> = if (currentHttpsOrigin != null && currentHttpsOrigin.startsWith("https://")) {
    DEFAULT_ALLOWED_WEBFONT_ORIGINS + currentHttpsOrigin
} else {
    DEFAULT_ALLOWED_WEBFONT_ORIGINS
}

private fun hasUnsafeUrlCharacters(value: String): Boolean = value.any { ch ->
    ch == '\\' || ch.code < 0x20 || ch.code == 0x7F
}

internal fun validateWebFontUrl(
    rawUrl: String?,
    allowedOrigins: Set<String> = defaultAllowedWebFontOrigins(),
): String? {
    val trimmed = rawUrl?.trim() ?: return null
    if (trimmed.isEmpty() || hasUnsafeUrlCharacters(trimmed)) return null
    if (trimmed.startsWith("//")) return null
    if (!trimmed.startsWith("https://", ignoreCase = true)) return null

    val parsed = parseHttpsUrlJs(trimmed, "")
    if (parsed.isEmpty()) return null
    val splitIdx = parsed.indexOf('\n')
    if (splitIdx <= 0) return null

    val origin = parsed.substring(0, splitIdx)
    val href = parsed.substring(splitIdx + 1)
    return if (origin in allowedOrigins) href else null
}

internal fun resolveWebFontUrl(
    href: String?,
    baseUrl: String?,
    allowedOrigins: Set<String> = defaultAllowedWebFontOrigins(),
): String? {
    val trimmed = href?.trim() ?: return null
    if (trimmed.isEmpty() || hasUnsafeUrlCharacters(trimmed)) return null
    if (trimmed.startsWith("//")) return null

    if (SCHEME_PREFIX_REGEX.containsMatchIn(trimmed)) {
        return validateWebFontUrl(trimmed, allowedOrigins)
    }

    val validatedBase = validateWebFontUrl(baseUrl, allowedOrigins) ?: return null
    val baseParsed = parseHttpsUrlJs(validatedBase, "")
    val baseSplitIdx = baseParsed.indexOf('\n')
    if (baseSplitIdx <= 0) return null
    val baseOrigin = baseParsed.substring(0, baseSplitIdx)

    val resolved = parseHttpsUrlJs(trimmed, validatedBase)
    if (resolved.isEmpty()) return null
    val resolvedSplitIdx = resolved.indexOf('\n')
    if (resolvedSplitIdx <= 0) return null

    val resolvedOrigin = resolved.substring(0, resolvedSplitIdx)
    val resolvedHref = resolved.substring(resolvedSplitIdx + 1)
    if (resolvedOrigin != baseOrigin || resolvedOrigin !in allowedOrigins) return null
    return resolvedHref
}

fun resolveAllowedCssUrl(
    rawCssUrl: String?,
    fallbackUrl: String,
    allowedOrigins: Set<String> = defaultAllowedWebFontOrigins(),
): String {
    val trimmed = rawCssUrl?.trim().orEmpty()
    if (trimmed.isEmpty()) return fallbackUrl
    val validated = validateWebFontUrl(trimmed, allowedOrigins)
    if (validated != null) return validated
    consoleWarn("[webfont] Rejected untrusted cssUrl: $trimmed; falling back to default")
    return fallbackUrl
}
