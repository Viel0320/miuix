// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package webfont

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.io.encoding.Base64

internal const val MAX_CSS_BYTES = 512 * 1024
internal const val MAX_FONT_BYTES = 5 * 1024 * 1024

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun(
    """
        function fetchTextJs(url, maxBytes, allowedOriginsCsv, onOk, onErr) {
            var settled = false;
            var controller = typeof AbortController !== 'undefined' ? new AbortController() : null;
            var timer = setTimeout(function () {
                if (controller) controller.abort();
            }, 10000);
            function doneOk(val) {
                if (settled) return;
                settled = true;
                clearTimeout(timer);
                onOk(val);
            }
            function doneErr(msg) {
                if (settled) return;
                settled = true;
                clearTimeout(timer);
                onErr(msg);
            }
            function isAllowedResponseUrl(respUrl) {
                if (!respUrl) return true;
                try {
                    var parsed = new URL(respUrl);
                    if (parsed.protocol !== 'https:') return false;
                    if (parsed.username || parsed.password) return false;
                    var allowed = allowedOriginsCsv ? allowedOriginsCsv.split(',') : [];
                    return allowed.indexOf(parsed.origin) !== -1;
                } catch (e) {
                    return false;
                }
            }
            function readBoundedBytes(r) {
                if (r.body && typeof r.body.getReader === 'function') {
                    var reader = r.body.getReader();
                    var chunks = [];
                    var total = 0;
                    function pump() {
                        return reader.read().then(function (res) {
                            if (res.done) {
                                var merged = new Uint8Array(total);
                                var offset = 0;
                                for (var i = 0; i < chunks.length; i++) {
                                    merged.set(chunks[i], offset);
                                    offset += chunks[i].length;
                                }
                                return merged;
                            }
                            var chunk = res.value;
                            total += chunk.byteLength;
                            if (total > maxBytes) {
                                reader.cancel().catch(function () {});
                                if (controller) controller.abort();
                                throw new Error('response too large: > ' + maxBytes);
                            }
                            chunks.push(chunk);
                            return pump();
                        });
                    }
                    return pump();
                }
                return r.arrayBuffer().then(function (buf) {
                    if (buf.byteLength > maxBytes) {
                        throw new Error('response too large: ' + buf.byteLength + ' > ' + maxBytes);
                    }
                    return new Uint8Array(buf);
                });
            }
            fetch(url, { credentials: 'omit', signal: controller ? controller.signal : undefined })
                .then(function (r) {
                    if (!r.ok) { doneErr('http ' + r.status); return null; }
                    if (!isAllowedResponseUrl(r.url)) {
                        if (controller) controller.abort();
                        doneErr('disallowed redirect origin');
                        return null;
                    }
                    var clHeader = r.headers ? r.headers.get('content-length') : null;
                    if (clHeader !== null && clHeader !== '') {
                        var cl = Number(clHeader);
                        if (isFinite(cl) && cl > maxBytes) {
                            if (controller) controller.abort();
                            doneErr('response too large: ' + cl + ' > ' + maxBytes);
                            return null;
                        }
                    }
                    return readBoundedBytes(r);
                })
                .then(function (bytes) {
                    if (bytes === null) return;
                    doneOk(new TextDecoder('utf-8').decode(bytes));
                })
                .catch(function (e) { doneErr(String(e)); });
        }
    """,
)
private external fun fetchTextJs(
    url: String,
    maxBytes: Int,
    allowedOriginsCsv: String,
    onOk: (String) -> Unit,
    onErr: (String) -> Unit,
)

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun(
    """
        function fetchBytesAsBase64Js(url, maxBytes, allowedOriginsCsv, requireHttps, onOk, onErr) {
            var settled = false;
            var controller = typeof AbortController !== 'undefined' ? new AbortController() : null;
            var timer = setTimeout(function () {
                if (controller) controller.abort();
            }, 15000);
            function doneOk(val) {
                if (settled) return;
                settled = true;
                clearTimeout(timer);
                onOk(val);
            }
            function doneErr(msg) {
                if (settled) return;
                settled = true;
                clearTimeout(timer);
                onErr(msg);
            }
            function isAllowedResponseUrl(respUrl) {
                if (!respUrl) return true;
                try {
                    var parsed = new URL(respUrl);
                    if (requireHttps && parsed.protocol !== 'https:') return false;
                    if (parsed.username || parsed.password) return false;
                    var allowed = allowedOriginsCsv ? allowedOriginsCsv.split(',') : [];
                    return allowed.indexOf(parsed.origin) !== -1;
                } catch (e) {
                    return false;
                }
            }
            function readBoundedBytes(r) {
                if (r.body && typeof r.body.getReader === 'function') {
                    var reader = r.body.getReader();
                    var chunks = [];
                    var total = 0;
                    function pump() {
                        return reader.read().then(function (res) {
                            if (res.done) {
                                var merged = new Uint8Array(total);
                                var offset = 0;
                                for (var i = 0; i < chunks.length; i++) {
                                    merged.set(chunks[i], offset);
                                    offset += chunks[i].length;
                                }
                                return merged;
                            }
                            var chunk = res.value;
                            total += chunk.byteLength;
                            if (total > maxBytes) {
                                reader.cancel().catch(function () {});
                                if (controller) controller.abort();
                                throw new Error('response too large: > ' + maxBytes);
                            }
                            chunks.push(chunk);
                            return pump();
                        });
                    }
                    return pump();
                }
                return r.arrayBuffer().then(function (buf) {
                    if (buf.byteLength > maxBytes) {
                        throw new Error('response too large: ' + buf.byteLength + ' > ' + maxBytes);
                    }
                    return new Uint8Array(buf);
                });
            }
            fetch(url, { credentials: 'omit', signal: controller ? controller.signal : undefined })
                .then(function (r) {
                    if (!r.ok) { doneErr('http ' + r.status); return null; }
                    if (!isAllowedResponseUrl(r.url)) {
                        if (controller) controller.abort();
                        doneErr('disallowed redirect origin');
                        return null;
                    }
                    var clHeader = r.headers ? r.headers.get('content-length') : null;
                    if (clHeader !== null && clHeader !== '') {
                        var cl = Number(clHeader);
                        if (isFinite(cl) && cl > maxBytes) {
                            if (controller) controller.abort();
                            doneErr('response too large: ' + cl + ' > ' + maxBytes);
                            return null;
                        }
                    }
                    return readBoundedBytes(r);
                })
                .then(function (bytes) {
                    if (bytes === null) return;
                    var chunks = [];
                    var step = 0x8000;
                    for (var i = 0; i < bytes.length; i += step) {
                        chunks.push(String.fromCharCode.apply(null, bytes.subarray(i, i + step)));
                    }
                    doneOk(btoa(chunks.join('')));
                })
                .catch(function (e) { doneErr(String(e)); });
        }
    """,
)
private external fun fetchBytesAsBase64Js(
    url: String,
    maxBytes: Int,
    allowedOriginsCsv: String,
    requireHttps: Boolean,
    onOk: (String) -> Unit,
    onErr: (String) -> Unit,
)

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun(
    """
        function consoleWarnJs(message) {
            if (typeof console !== 'undefined' && console.warn) console.warn(message);
        }
    """,
)
external fun consoleWarn(message: String)

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun(
    """
        function queryParamJs(name) {
            try {
                var p = new URLSearchParams(window.location.search);
                return p.get(name) || '';
            } catch (e) {
                return '';
            }
        }
    """,
)
external fun queryParam(name: String): String

internal suspend fun fetchTextOrNull(
    url: String,
    maxBytes: Int = MAX_CSS_BYTES,
    allowedOrigins: Set<String> = defaultAllowedWebFontOrigins(),
): String? {
    val validated = validateWebFontUrl(url, allowedOrigins)
    if (validated == null) {
        consoleWarn("[webfont] fetchText blocked untrusted URL: $url")
        return null
    }
    return suspendCancellableCoroutine { cont ->
        fetchTextJs(
            validated,
            maxBytes,
            allowedOrigins.joinToString(","),
            { ok -> if (cont.isActive) cont.resume(ok) },
            { err ->
                if (cont.isActive) {
                    consoleWarn("[webfont] fetchText failed: $validated -> $err")
                    cont.resume(null)
                }
            },
        )
    }
}

internal suspend fun fetchBytesOrNull(
    url: String,
    maxBytes: Int = MAX_FONT_BYTES,
    allowedOrigins: Set<String> = defaultAllowedWebFontOrigins(),
): ByteArray? {
    val validated = validateWebFontUrl(url, allowedOrigins)
    if (validated == null) {
        consoleWarn("[webfont] fetchBytes blocked untrusted URL: $url")
        return null
    }
    return suspendCancellableCoroutine { cont ->
        fetchBytesAsBase64Js(
            validated,
            maxBytes,
            allowedOrigins.joinToString(","),
            true,
            { b64 ->
                if (cont.isActive) {
                    cont.resume(runCatching { Base64.decode(b64) }.getOrNull())
                }
            },
            { err ->
                if (cont.isActive) {
                    consoleWarn("[webfont] fetchBytes failed: $validated -> $err")
                    cont.resume(null)
                }
            },
        )
    }
}

internal suspend fun fetchLocalAssetBytesOrNull(
    assetPath: String,
    maxBytes: Int = MAX_FONT_BYTES,
): ByteArray? {
    val trimmed = assetPath.trim()
    if (trimmed.isEmpty() || trimmed.startsWith("//") || trimmed.contains("://") || trimmed.contains('\\') || trimmed.contains("..")) {
        consoleWarn("[webfont] fetchLocalAsset blocked invalid path: $assetPath")
        return null
    }
    val pageOrigin = currentPageOrigin()
    return suspendCancellableCoroutine { cont ->
        fetchBytesAsBase64Js(
            trimmed,
            maxBytes,
            pageOrigin,
            false,
            { b64 ->
                if (cont.isActive) {
                    cont.resume(runCatching { Base64.decode(b64) }.getOrNull())
                }
            },
            { err ->
                if (cont.isActive) {
                    consoleWarn("[webfont] fetchLocalAsset failed: $trimmed -> $err")
                    cont.resume(null)
                }
            },
        )
    }
}
