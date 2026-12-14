package io.legado.app.ui.autoTask

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import io.legado.app.R
import io.legado.app.data.entities.Book
import io.legado.app.help.config.LocalConfig
import io.legado.app.model.AutoTaskBookSettings
import io.legado.app.ui.widget.compose.AppDialogSliderRow
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.AppDialogSwitchRow
import io.legado.app.ui.widget.compose.ComposeEditDialog
import io.legado.app.utils.toastOnUi

/**
 * 自动更新任务编辑弹窗（Compose 版），支持单本与批量两种场景。
 *
 * 取代原来的 `DialogBookAutoTaskBinding` + `alert { customView }` 写法。
 */
class BookAutoTaskComposeDialog : ComposeEditDialog() {

    private var titleText: String? = null
    private var initial: AutoTaskBookSettings = AutoTaskBookSettings()
    private var settingsSink: ((AutoTaskBookSettings) -> Unit)? = null

    private var enabledState by mutableStateOf(true)
    private var notifyState by mutableStateOf(true)
    private var cacheState by mutableStateOf(false)
    private var intervalState by mutableIntStateOf(AutoTaskBookSettings.DEFAULT_INTERVAL_HOURS)

    override val dialogTitle: String
        get() = titleText ?: getString(R.string.auto_task_book_update)

    /** 用已算好的初始配置打开（单本 / 批量由调用方决定保存方式）。 */
    fun setup(
        title: String,
        initialSettings: AutoTaskBookSettings,
        onSave: (AutoTaskBookSettings) -> Unit
    ) {
        titleText = title
        initial = initialSettings
        settingsSink = onSave
        enabledState = initialSettings.enabled
        notifyState = initialSettings.notifyEnabled
        cacheState = initialSettings.cacheEnabled
        intervalState = initialSettings.intervalHours
    }

    @Composable
    override fun FormContent(style: AppDialogStyle) {
        Column {
            AppDialogSwitchRow(
                text = getString(R.string.auto_task_enable),
                checked = enabledState,
                onCheckedChange = { enabledState = it }
            )
            Spacer(Modifier.height(8.dp))
            AppDialogSwitchRow(
                text = getString(R.string.auto_task_notify_switch),
                checked = notifyState,
                onCheckedChange = { notifyState = it }
            )
            Spacer(Modifier.height(8.dp))
            AppDialogSwitchRow(
                text = getString(R.string.auto_task_cache_switch),
                checked = cacheState,
                onCheckedChange = { cacheState = it }
            )
            Spacer(Modifier.height(8.dp))
            AppDialogSliderRow(
                title = getString(R.string.auto_task_interval),
                value = intervalState,
                range = AutoTaskBookSettings.MIN_INTERVAL_HOURS..AutoTaskBookSettings.MAX_INTERVAL_HOURS,
                onValueChange = { intervalState = it },
                showStepper = true
            )
        }
    }

    override fun onConfirm(): Boolean {
        val settings = AutoTaskBookSettings(
            enabled = enabledState,
            notifyEnabled = notifyState,
            cacheEnabled = cacheState,
            intervalHours = intervalState
        ).normalized()
        settingsSink?.invoke(settings)
        return true
    }

    companion object {
        fun defaultSettings(): AutoTaskBookSettings = AutoTaskBookSettings(
            enabled = true,
            notifyEnabled = true,
            cacheEnabled = false,
            intervalHours = LocalConfig.bookAutoTaskIntervalHours.coerceIn(
                AutoTaskBookSettings.MIN_INTERVAL_HOURS,
                AutoTaskBookSettings.MAX_INTERVAL_HOURS
            )
        )

        fun show(
            activity: FragmentActivity,
            title: String,
            initialSettings: AutoTaskBookSettings,
            onSave: (AutoTaskBookSettings) -> Unit
        ) {
            BookAutoTaskComposeDialog().apply {
                setup(title, initialSettings, onSave)
            }.show(activity.supportFragmentManager, "BookAutoTaskComposeDialog")
        }

        fun forBook(activity: FragmentActivity, book: Book, onSaved: (() -> Unit)? = null) {
            val key = "BookAutoTaskComposeDialog"
            (activity.supportFragmentManager.findFragmentByTag(key) as? BookAutoTaskComposeDialog)
                ?.let { it.dismissAllowingStateLoss() }
            show(
                activity = activity,
                title = activity.getString(R.string.auto_task_book_update),
                initialSettings = defaultSettings()
            ) { settings ->
                val displayName = book.name.ifBlank { book.bookUrl }
                runCatching {
                    io.legado.app.model.AutoTask.upsert(
                        io.legado.app.model.AutoTaskBookConfig.buildRule(
                            book = book,
                            settings = settings,
                            name = activity.getString(
                                R.string.auto_task_book_update_name,
                                displayName
                            )
                        )
                    )
                    LocalConfig.bookAutoTaskIntervalHours = settings.intervalHours
                }.onSuccess {
                    activity.toastOnUi(
                        if (settings.enabled) R.string.auto_task_book_update_saved
                        else R.string.auto_task_book_update_deleted
                    )
                    onSaved?.invoke()
                }.onFailure { error ->
                    activity.toastOnUi(
                        activity.getString(
                            R.string.auto_task_failed,
                            error.localizedMessage ?: activity.getString(R.string.error)
                        )
                    )
                }
            }
        }
    }
}