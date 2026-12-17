// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package webfont

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WebFontSecurityTest {

    private val defaultCssUrl = "https://i02.appmifile.com/i18n/fonts/MiSans/vf/index.css"

    @Test
    fun defaultAllowedCssUrlIsAccepted() {
        assertEquals(
            defaultCssUrl,
            validateWebFontUrl(defaultCssUrl, DEFAULT_ALLOWED_WEBFONT_ORIGINS),
        )
        assertEquals(
            defaultCssUrl,
            validateWebFontUrl(
                "https://i02.appmifile.com:443/i18n/fonts/MiSans/vf/index.css",
                DEFAULT_ALLOWED_WEBFONT_ORIGINS,
            ),
        )
        assertEquals(
            defaultCssUrl,
            resolveAllowedCssUrl(defaultCssUrl, defaultCssUrl, DEFAULT_ALLOWED_WEBFONT_ORIGINS),
        )
    }

    @Test
    fun untrustedCssUrlsFallBackToDefault() {
        val untrustedInputs = listOf(
            "",
            "   ",
            "http://127.0.0.1:8080/canary.css",
            "http://i02.appmifile.com/i18n/fonts/MiSans/vf/index.css",
            "//i02.appmifile.com/i18n/fonts/MiSans/vf/index.css",
            "//untrusted.example/probe.css",
            "data:text/css,@font-face{}",
            "javascript:alert(1)",
            "blob:https://i02.appmifile.com/1234",
            "https://untrusted.example/index.css",
            "https://i02.appmifile.com.evil.example/index.css",
            "https://i02.appmifile.com@evil.example/index.css",
            "https://i02.appmifile.com:8443/i18n/fonts/MiSans/vf/index.css",
            "https://i02.appmifile.com\\@evil.example/index.css",
            "not a valid url",
        )

        for (input in untrustedInputs) {
            assertNull(
                validateWebFontUrl(input, DEFAULT_ALLOWED_WEBFONT_ORIGINS),
                "Expected validateWebFontUrl to reject: $input",
            )
            assertEquals(
                defaultCssUrl,
                resolveAllowedCssUrl(input, defaultCssUrl, DEFAULT_ALLOWED_WEBFONT_ORIGINS),
                "Expected resolveAllowedCssUrl to fall back for: $input",
            )
        }
    }

    @Test
    fun currentHttpsOriginCanBeAllowlistedButHttpOriginCannot() {
        val withHttpsOrigin = defaultAllowedWebFontOrigins(currentHttpsOrigin = "https://demo.miuix.dev")
        assertEquals(
            "https://demo.miuix.dev/fonts/index.css",
            validateWebFontUrl("https://demo.miuix.dev/fonts/index.css", withHttpsOrigin),
        )
        assertNull(
            validateWebFontUrl("http://demo.miuix.dev/fonts/index.css", withHttpsOrigin),
        )

        val withHttpOrigin = defaultAllowedWebFontOrigins(currentHttpsOrigin = "http://127.0.0.1:8080")
        assertNull(
            validateWebFontUrl("http://127.0.0.1:8080/canary.css", withHttpOrigin),
        )
        assertEquals(DEFAULT_ALLOWED_WEBFONT_ORIGINS, withHttpOrigin)
    }

    @Test
    fun parseCssFontFacesAcceptsAllowlistedAbsoluteAndRelativeUrls() {
        val css =
            """
            @font-face {
                font-family: 'MiSans';
                font-weight: 400;
                src: url('./MiSans-VF.0.woff2') format('woff2');
                unicode-range: U+4E00-4E10;
            }
            @font-face {
                font-family: 'MiSans';
                font-weight: 500;
                src: url('MiSans-VF.1.woff2') format('woff2');
                unicode-range: U+4E11-4E20;
            }
            @font-face {
                font-family: 'MiSans';
                font-weight: 600;
                src: url('/i18n/fonts/MiSans/vf/MiSans-VF.2.woff2') format('woff2');
                unicode-range: U+4E21-4E30;
            }
            @font-face {
                font-family: 'MiSans';
                font-weight: 700;
                src: url('https://i02.appmifile.com/i18n/fonts/MiSans/vf/MiSans-VF.3.woff2') format('woff2');
                unicode-range: U+4E31-4E40;
            }
            """.trimIndent()

        val decls = parseCssFontFaces(
            css = css,
            baseUrl = defaultCssUrl,
            allowedOrigins = DEFAULT_ALLOWED_WEBFONT_ORIGINS,
        )

        assertEquals(
            listOf(
                "https://i02.appmifile.com/i18n/fonts/MiSans/vf/MiSans-VF.0.woff2",
                "https://i02.appmifile.com/i18n/fonts/MiSans/vf/MiSans-VF.1.woff2",
                "https://i02.appmifile.com/i18n/fonts/MiSans/vf/MiSans-VF.2.woff2",
                "https://i02.appmifile.com/i18n/fonts/MiSans/vf/MiSans-VF.3.woff2",
            ),
            decls.map { it.url },
        )
    }

    @Test
    fun parseCssFontFacesRejectsUntrustedSchemesHostsAndProtocolRelativeUrls() {
        val css =
            """
            @font-face {
                src: url('http://127.0.0.1:8080/canary.woff2') format('woff2');
                unicode-range: U+4E00;
            }
            @font-face {
                src: url('//untrusted.example/probe.woff2') format('woff2');
                unicode-range: U+4E01;
            }
            @font-face {
                src: url('//i02.appmifile.com/i18n/fonts/MiSans/vf/0.woff2') format('woff2');
                unicode-range: U+4E02;
            }
            @font-face {
                src: url('data:font/woff2;base64,d09GMgABAAAAAA==') format('woff2');
                unicode-range: U+4E03;
            }
            @font-face {
                src: url('javascript:alert(1)') format('woff2');
                unicode-range: U+4E04;
            }
            @font-face {
                src: url('blob:https://i02.appmifile.com/1234') format('woff2');
                unicode-range: U+4E05;
            }
            @font-face {
                src: url('https://untrusted.example/evil.woff2') format('woff2');
                unicode-range: U+4E06;
            }
            @font-face {
                src: url('/\\untrusted.example/evil.woff2') format('woff2');
                unicode-range: U+4E07;
            }
            """.trimIndent()

        val declsWithTrustedBase = parseCssFontFaces(
            css = css,
            baseUrl = defaultCssUrl,
            allowedOrigins = DEFAULT_ALLOWED_WEBFONT_ORIGINS,
        )
        assertTrue(declsWithTrustedBase.isEmpty(), "Expected no declarations, got: $declsWithTrustedBase")

        val relativeWithUntrustedBase = parseCssFontFaces(
            css = "@font-face { src: url('./canary.woff2') format('woff2'); unicode-range: U+4E00; }",
            baseUrl = "http://127.0.0.1:8080/canary.css",
            allowedOrigins = DEFAULT_ALLOWED_WEBFONT_ORIGINS,
        )
        assertTrue(relativeWithUntrustedBase.isEmpty())
    }

    @Test
    fun parseCssFontFacesSkipsUntrustedSrcEntryAndUsesTrustedFallback() {
        val css =
            """
            @font-face {
                src: url('http://127.0.0.1:8080/canary.woff2') format('woff2'),
                     url('./MiSans-VF.0.woff2') format('woff2');
                unicode-range: U+4E00;
            }
            """.trimIndent()

        val decls = parseCssFontFaces(
            css = css,
            baseUrl = defaultCssUrl,
            allowedOrigins = DEFAULT_ALLOWED_WEBFONT_ORIGINS,
        )
        assertEquals(1, decls.size)
        assertEquals(
            "https://i02.appmifile.com/i18n/fonts/MiSans/vf/MiSans-VF.0.woff2",
            decls.single().url,
        )
    }

    @Test
    fun parseCssFontFacesCapsDeclarationCount() {
        val css = buildString {
            repeat(MAX_FONT_FACE_DECLARATIONS + 44) { idx ->
                append("@font-face { src: url('./subset-$idx.woff2') format('woff2'); unicode-range: U+4E00; }\n")
            }
        }

        val decls = parseCssFontFaces(
            css = css,
            baseUrl = defaultCssUrl,
            allowedOrigins = DEFAULT_ALLOWED_WEBFONT_ORIGINS,
        )
        assertEquals(MAX_FONT_FACE_DECLARATIONS, decls.size)
    }
}
