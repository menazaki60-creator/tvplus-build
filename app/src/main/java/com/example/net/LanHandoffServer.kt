package com.example.net

import android.content.Context
import android.net.wifi.WifiManager
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * A one-time hand-off page served by the TV itself over the local network.
 *
 * The phone scans the QR on screen, opens this page, pastes the playlist details and posts them
 * back. Nothing leaves the house: there is no outside server, the listener binds to the LAN
 * address only, the URL carries a one-time token, and the socket closes as soon as the values
 * arrive or the five minutes are up. Credentials are handed straight to [onValues] and are never
 * logged, written to disk, or sent anywhere else.
 */
class LanHandoffServer(
    private val context: Context,
    private val onValues: (Map<String, String>) -> Unit,
    private val onExpired: () -> Unit = {},
) {
    private val running = AtomicBoolean(false)
    private var socket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var expiryThread: Thread? = null

    val token: String = randomToken()
    var port: Int = 0
        private set
    val localAddress: String? get() = findLanAddress()

    /** The URL the QR encodes. Null until [start] has a socket. */
    val url: String? get() {
        val host = localAddress ?: return null
        if (port == 0) return null
        return "http://$host:$port/$token"
    }

    fun start() {
        if (!running.compareAndSet(false, true)) return
        var bound: ServerSocket? = null
        var chosen = 0
        for (candidate in 8731..8741) {
            try {
                bound = ServerSocket()
                bound.reuseAddress = true
                bound.bind(InetSocketAddress(candidate), 4)
                chosen = candidate
                break
            } catch (t: Throwable) {
                bound?.close()
                bound = null
            }
        }
        if (bound == null) {
            running.set(false)
            onExpired()
            return
        }
        port = chosen
        socket = bound
        acceptThread = thread(isDaemon = true, name = "lan-handoff") {
            while (running.get()) {
                val client = try {
                    bound.accept()
                } catch (t: Throwable) {
                    break
                }
                try {
                    handle(client)
                } catch (t: Throwable) {
                    // A malformed request must not take the app down; the page just fails to load.
                } finally {
                    try { client.close() } catch (_: Throwable) { }
                }
            }
        }
        expiryThread = thread(isDaemon = true, name = "lan-handoff-expiry") {
            try { Thread.sleep(EXPIRY_MS) } catch (_: InterruptedException) { }
            if (running.get()) {
                stop()
                onExpired()
            }
        }
    }

    fun stop() {
        if (!running.compareAndSet(true, false)) return
        try { socket?.close() } catch (_: Throwable) { }
        socket = null
        expiryThread?.interrupt()
        expiryThread = null
    }

    private fun handle(client: Socket) {
        client.soTimeout = 10_000
        val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.UTF_8))
        val requestLine = reader.readLine() ?: return
        val parts = requestLine.split(' ')
        if (parts.size < 2) return
        val method = parts[0]
        val path = parts[1]
        var contentLength = 0
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isEmpty()) break
            val idx = line.indexOf(':')
            if (idx > 0) {
                val name = line.substring(0, idx).trim().lowercase()
                val value = line.substring(idx + 1).trim()
                if (name == "content-length") contentLength = value.toIntOrNull() ?: 0
            }
        }
        val body = if (method == "POST" && contentLength > 0) {
            val buf = CharArray(contentLength)
            var read = 0
            while (read < contentLength) {
                val n = reader.read(buf, read, contentLength - read)
                if (n <= 0) break
                read += n
            }
            String(buf, 0, read)
        } else ""

        val pathToken = path.trim('/').substringBefore('?')
        when {
            method == "GET" && pathToken == token -> respond(client, 200, formPage())
            method == "GET" -> respond(client, 200, codePage())
            method == "POST" && pathToken == "code" -> {
                val fields = parseForm(body)
                if (fields["code"]?.trim()?.equals(token, ignoreCase = true) == true) {
                    respond(client, 200, formPage())
                } else {
                    respond(client, 200, codePage(error = true))
                }
            }
            method == "POST" && pathToken == token -> {
                val fields = parseForm(body)
                val cleaned = fields.filterValues { it.isNotBlank() }
                if (cleaned["url"].isNullOrBlank() && cleaned["server"].isNullOrBlank()) {
                    respond(client, 200, formPage(error = true))
                } else {
                    respond(client, 200, donePage())
                    stop()
                    onValues(cleaned)
                }
            }
            else -> respond(client, 404, "<html><body style=\"background:#0B0B0D;color:#eee;font-family:sans-serif\"><p>Not found.</p></body></html>")
        }
    }

    private fun parseForm(body: String): Map<String, String> =
        body.split('&').mapNotNull { pair ->
            val i = pair.indexOf('=')
            if (i <= 0) null else
                URLDecoder.decode(pair.substring(0, i), "UTF-8") to
                    URLDecoder.decode(pair.substring(i + 1), "UTF-8")
        }.toMap()

    private fun respond(client: Socket, code: Int, html: String) {
        val bytes = html.toByteArray(Charsets.UTF_8)
        val header = "HTTP/1.1 $code OK\r\n" +
            "Content-Type: text/html; charset=utf-8\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Cache-Control: no-store\r\n" +
            "Connection: close\r\n\r\n"
        val out: OutputStream = client.getOutputStream()
        out.write(header.toByteArray(Charsets.UTF_8))
        out.write(bytes)
        out.flush()
    }

    private fun shell(title: String, inner: String): String = """
        <!doctype html><html><head><meta charset="utf-8">
        <meta name="viewport" content="width=device-width,initial-scale=1">
        <title>$title</title>
        <style>
        body{margin:0;background:#0B0B0D;color:#F2F2F5;font-family:-apple-system,Segoe UI,Roboto,sans-serif}
        .wrap{max-width:460px;margin:0 auto;padding:28px 20px 40px}
        h1{font-size:20px;font-weight:650;margin:6px 0 4px}
        p{color:#9AA0A6;font-size:14px;line-height:1.45}
        label{display:block;margin:16px 0 6px;font-size:13px;color:#C9CDD2}
        input{width:100%;box-sizing:border-box;padding:13px 14px;border-radius:11px;border:1px solid #2A2A30;
        background:#141417;color:#F2F2F5;font-size:16px}
        button{margin-top:22px;width:100%;padding:15px;border:0;border-radius:12px;background:#E11D2E;
        color:#fff;font-size:16px;font-weight:650}
        .err{color:#FF6B6B;font-size:13px;margin-top:12px}
        .ok{font-size:17px;margin-top:24px}
        .code{font-size:34px;letter-spacing:6px;font-weight:700;color:#E11D2E;text-align:center;margin:18px 0}
        </style></head><body><div class="wrap">$inner</div></body></html>
    """.trimIndent()

    private fun formPage(error: Boolean = false): String = shell(
        "Add a playlist",
        """
        <h1>Add a playlist</h1>
        <p>Type the details here and send them to the TV. This page works once, from your own network.</p>
        <form method="post" action="/$token">
          <label for="url">Playlist URL (M3U)</label>
          <input id="url" name="url" inputmode="url" autocapitalize="off" autocorrect="off" placeholder="http://example.com/list.m3u">
          <p style="text-align:center;margin:16px 0 0;color:#6B7075">or an Xtream account</p>
          <label for="server">Server</label>
          <input id="server" name="server" inputmode="url" autocapitalize="off" autocorrect="off" placeholder="http://example.com:8080">
          <label for="user">Username</label>
          <input id="user" name="user" autocapitalize="off" autocorrect="off">
          <label for="pass">Password</label>
          <input id="pass" name="pass" type="password">
          <label for="name">Name (optional)</label>
          <input id="name" name="name" placeholder="My playlist">
          <label>Guides (optional)</label>
          <div id="guides"></div>
          <div style="display:flex;gap:8px;margin-top:8px">
            <input id="guideadd" inputmode="url" autocapitalize="off" autocorrect="off" placeholder="http://example.com/guide.xml.gz" style="flex:1">
            <button type="button" onclick="addGuide()" style="width:auto;margin-top:0;padding:13px 16px">Add</button>
          </div>
          <input type="hidden" id="guidesfield" name="guides">
          <p style="margin:8px 0 0;color:#6B7075;font-size:13px">Add as many guides as you have. Each one is matched on its own, so a channel shows programmes if any of them covers it. Leave the list empty and the app uses the guide the playlist declares.</p>
          <button type="submit">Send to the TV</button>
          ${if (error) "<p class=\"err\">The TV needs a playlist URL or an Xtream server.</p>" else ""}
        </form>
        <script>
        var guides = [];
        function render() {
          var box = document.getElementById('guides');
          box.innerHTML = '';
          guides.forEach(function (g, i) {
            var row = document.createElement('div');
            row.style.cssText = 'display:flex;align-items:center;gap:8px;margin-top:8px;background:#141417;border:1px solid #2A2A30;border-radius:11px;padding:10px 12px';
            var text = document.createElement('div');
            text.style.cssText = 'flex:1;font-size:13px;color:#C9CDD2;word-break:break-all';
            text.textContent = g;
            var remove = document.createElement('button');
            remove.type = 'button';
            remove.textContent = 'Remove';
            remove.style.cssText = 'width:auto;margin:0;padding:8px 10px;background:#2A2A30;color:#F2F2F5;font-size:13px';
            remove.onclick = function () { guides.splice(i, 1); render(); };
            row.appendChild(text);
            row.appendChild(remove);
            box.appendChild(row);
          });
          document.getElementById('guidesfield').value = guides.join('\n');
        }
        function addGuide() {
          var input = document.getElementById('guideadd');
          var value = (input.value || '').trim();
          if (!value) return;
          if (guides.indexOf(value) < 0) guides.push(value);
          input.value = '';
          render();
        }
        </script>
        """,
    )

    private fun codePage(error: Boolean = false): String = shell(
        "Enter the code",
        """
        <h1>Enter the code</h1>
        <p>Type the code shown on the TV.</p>
        <form method="post" action="/code">
          <label for="code">Code</label>
          <input id="code" name="code" inputmode="text" autocapitalize="characters" autocorrect="off" maxlength="8">
          <button type="submit">Continue</button>
          ${if (error) "<p class=\"err\">That code did not match. Check the TV screen.</p>" else ""}
        </form>
        """,
    )

    private fun donePage(): String = shell(
        "Sent",
        """
        <h1 class="ok">Sent to the TV</h1>
        <p>The playlist is being added. You can close this page.</p>
        """,
    )

    companion object {
        const val EXPIRY_MS = 5 * 60 * 1000L

        private const val ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789"

        fun randomToken(): String {
            val rnd = SecureRandom()
            val sb = StringBuilder()
            repeat(6) { sb.append(ALPHABET[rnd.nextInt(ALPHABET.length)]) }
            return sb.toString()
        }

        /** The IPv4 address of the Wi-Fi or Ethernet interface, or null when there is none. */
        fun findLanAddress(): String? {
            try {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
                for (nif in interfaces) {
                    if (!nif.isUp || nif.isLoopback) continue
                    for (addr in nif.inetAddresses) {
                        if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                            return addr.hostAddress
                        }
                    }
                }
            } catch (_: Throwable) {
            }
            return null
        }

        /** True when the TV is on Wi-Fi (the usual case where a phone can reach it). */
        fun isOnWifi(context: Context): Boolean = try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            wm?.isWifiEnabled == true
        } catch (_: Throwable) {
            false
        }
    }
}
