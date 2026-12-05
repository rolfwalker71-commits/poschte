package ch.rolfwalker.poschte.core

import java.net.URI

/** An invitation: https://<server>/join#<code>, or poschte://join?server=<url>#<code> from the join page. */
data class JoinLink(val server: String, val code: String) {
    val host: String get() = URI(server).host

    companion object {
        fun parse(text: String, allowHttp: Boolean): JoinLink? = runCatching {
            var uri = URI(text.trim())
            val code = uri.fragment.orEmpty()
            if (uri.scheme == "poschte") {
                require(uri.host == "join")
                uri = URI(uri.query.removePrefix("server=").trimEnd('/') + "/join")
            }
            require(uri.scheme == "https" || (allowHttp && uri.scheme == "http"))
            // No user info: "https://poschte.example.ch@evil.example" must not look trustworthy.
            require(!uri.host.isNullOrEmpty() && uri.rawUserInfo == null && uri.path == "/join")
            require(code.matches(Regex("[A-Za-z0-9_-]{10,100}")))
            val port = if (uri.port == -1) "" else ":${uri.port}"
            JoinLink("${uri.scheme}://${uri.host}$port", code)
        }.getOrNull()
    }
}
