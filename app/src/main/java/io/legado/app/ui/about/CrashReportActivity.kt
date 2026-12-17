package io.legado.app.ui.about

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.text.method.ScrollingMovementMethod
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import io.legado.app.R

/**
 * 崩溃弹窗：整屏可滚动的完整堆栈（原来的 Toast 会被系统截断成 2 行）。
 *
 * 由 CrashHandler 在 uncaughtException 时启动。
 */
class CrashReportActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val stack = intent.getStringExtra(EXTRA_STACK).orEmpty()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            setBackgroundColor(0xFFFFFFFF.toInt())
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        root.addView(TextView(this).apply {
            text = getString(R.string.crash_log)
            textSize = 20f
            setTextColor(0xFF000000.toInt())
            setPadding(0, 0, 0, dp(8))
        })

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
            isFillViewport = true
        }
        val tv = TextView(this).apply {
            text = stack
            textSize = 12f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(0xFF000000.toInt())
            setTextIsSelectable(true)
            movementMethod = ScrollingMovementMethod()
            setPadding(0, 0, 0, dp(8))
        }
        scroll.addView(tv)
        root.addView(scroll)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        btnRow.addView(Button(this).apply {
            text = getString(R.string.copy_text)
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("crash", stack))
                Toast.makeText(this@CrashReportActivity, R.string.copy_complete, Toast.LENGTH_SHORT)
                    .show()
            }
        })
        btnRow.addView(Button(this).apply {
            text = getString(R.string.close)
            setOnClickListener { finish() }
        })
        root.addView(btnRow)

        setContentView(root)
    }

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density + 0.5f).toInt()

    companion object {
        const val EXTRA_STACK = "stack"
    }
}
