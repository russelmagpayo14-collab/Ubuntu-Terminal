package com.local.ubuntu

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.content.Intent
import androidx.activity.addCallback
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient
import com.termux.view.TerminalView
import com.termux.view.TerminalViewClient

class MainActivity : ComponentActivity(), TerminalViewClient, TerminalSessionClient {
    private lateinit var terminal: TerminalView
    private lateinit var session: TerminalSession
    private var ctrl = false // tap CTRL again to release

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startForegroundService(Intent(this, KeepAliveService::class.java))
        onBackPressedDispatcher.addCallback(this) { moveTaskToBack(true) }
        terminal = TerminalView(this, null).apply {
            setTerminalViewClient(this@MainActivity)
            setTextSize((14 * resources.displayMetrics.scaledDensity).toInt())
            isFocusable = true
            isFocusableInTouchMode = true
        }
        val ubuntu = Ubuntu(this)
        setContent {
            var status by remember { mutableStateOf("Starting…") }
            var ready by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                try {
                    withContext(Dispatchers.IO) { ubuntu.install { status = it } }
                    session = ubuntu.newSession(this@MainActivity)
                    terminal.attachSession(session)
                    ready = true
                } catch (e: Exception) {
                    status = "Setup failed: ${e.message}\nClose the app and open it again."
                }
            }
            Column(Modifier.fillMaxSize().background(Color.Black)) {
                if (ready) {
                    AndroidView(factory = { terminal }, modifier = Modifier.weight(1f).fillMaxWidth())
                    ExtraKeys()
                } else {
                    Text(status, color = Color.White, modifier = Modifier.padding(24.dp))
                }
            }
        }
    }

    @Composable
    private fun ExtraKeys() {
        var ctrlOn by remember { mutableStateOf(false) }
        val keys = listOf(
            "ESC" to "\u001b", "TAB" to "\t", "CTRL" to "",
            "←" to "\u001b[D", "↑" to "\u001b[A", "↓" to "\u001b[B", "→" to "\u001b[C",
        )
        Row(Modifier.fillMaxWidth()) {
            keys.forEach { (label, code) ->
                Text(
                    label,
                    color = if (label == "CTRL" && ctrlOn) Color.Green else Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).clickable {
                        if (label == "CTRL") {
                            ctrl = !ctrl
                            ctrlOn = ctrl
                        } else session.write(code)
                    }.padding(vertical = 12.dp),
                )
            }
        }
    }

    override fun onDestroy() {
        if (::session.isInitialized) session.finishIfRunning()
        stopService(Intent(this, KeepAliveService::class.java))
        super.onDestroy()
    }

    private fun clipboard() = getSystemService(ClipboardManager::class.java)

    // Session events
    override fun onTextChanged(changedSession: TerminalSession) = terminal.onScreenUpdated()
    override fun onTitleChanged(changedSession: TerminalSession) {}
    override fun onSessionFinished(finishedSession: TerminalSession) = finish()
    override fun onCopyTextToClipboard(session: TerminalSession, text: String?) {
        clipboard().setPrimaryClip(ClipData.newPlainText("terminal", text))
    }
    override fun onPasteTextFromClipboard(session: TerminalSession?) {
        val text = clipboard().primaryClip?.getItemAt(0)?.coerceToText(this) ?: return
        this.session.emulator?.paste(text.toString())
    }
    override fun onBell(session: TerminalSession) {}
    override fun onColorsChanged(session: TerminalSession) = terminal.invalidate()
    override fun onTerminalCursorStateChange(state: Boolean) {}
    override fun getTerminalCursorStyle(): Int? = null

    // View events
    override fun onScale(scale: Float) = 1f
    override fun onSingleTapUp(e: MotionEvent) {
        terminal.requestFocus()
        getSystemService(InputMethodManager::class.java).showSoftInput(terminal, 0)
    }
    override fun shouldBackButtonBeMappedToEscape() = false
    override fun shouldEnforceCharBasedInput() = true
    override fun shouldUseCtrlSpaceWorkaround() = false
    override fun isTerminalViewSelected() = true
    override fun copyModeChanged(copyMode: Boolean) {}
    override fun onKeyDown(keyCode: Int, e: KeyEvent, session: TerminalSession) = false
    override fun onKeyUp(keyCode: Int, e: KeyEvent) = false
    override fun onLongPress(event: MotionEvent) = false
    override fun readControlKey() = ctrl
    override fun readAltKey() = false
    override fun readShiftKey() = false
    override fun readFnKey() = false
    override fun onCodePoint(codePoint: Int, ctrlDown: Boolean, session: TerminalSession) = false
    override fun onEmulatorSet() {}

    // Logging
    override fun logError(tag: String?, message: String?) {}
    override fun logWarn(tag: String?, message: String?) {}
    override fun logInfo(tag: String?, message: String?) {}
    override fun logDebug(tag: String?, message: String?) {}
    override fun logVerbose(tag: String?, message: String?) {}
    override fun logStackTraceWithMessage(tag: String?, message: String?, e: Exception?) {}
    override fun logStackTrace(tag: String?, e: Exception?) {}
}
