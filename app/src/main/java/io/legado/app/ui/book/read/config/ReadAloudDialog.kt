package io.legado.app.ui.book.read.config

import android.content.DialogInterface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.constant.EventBus
import io.legado.app.help.config.AppConfig
import io.legado.app.model.ReadAloud
import io.legado.app.model.ReadBook
import io.legado.app.service.BaseReadAloudService
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixSlider
import io.legado.app.ui.widget.compose.LegadoMiuixSwitch
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.observeEvent
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.toastOnUi

/**
 * 朗读控制面板（Compose 版）。
 *
 * 取代 dialog_read_aloud.xml：底部面板、播放控制、定时、语速、功能入口全部 Compose 化。
 */
class ReadAloudDialog : ComposeDialogFragment() {

    private val callBack: CallBack? get() = activity as? CallBack

    override val dialogGravity: Int = Gravity.BOTTOM
    override val dialogWindowAnimations: Int = R.style.AnimDialogBottom
    override val dialogWidth: Int = ViewGroup.LayoutParams.MATCH_PARENT
    override val dialogHeight: Int = ViewGroup.LayoutParams.WRAP_CONTENT

    private var paused by mutableStateOf(false)
    private var timerMinutes by mutableIntStateOf(0)
    private var ttsSpeed by mutableIntStateOf(0)
    private var followSys by mutableStateOf(true)

    override fun onStart() {
        super.onStart()
        dialog?.window?.applyReaderBottomSheetWindow()
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        (activity as? ReadBookActivity)?.let { it.bottomDialog-- }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        observeEvent<Int>(EventBus.ALOUD_STATE) {
            paused = BaseReadAloudService.pause
        }
        observeEvent<Int>(EventBus.READ_ALOUD_DS) {
            timerMinutes = it
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val bottomDialog = (activity as ReadBookActivity).bottomDialog++
        if (bottomDialog > 0) {
            dismissAllowingStateLoss()
            return View(requireContext())
        }
        paused = BaseReadAloudService.pause
        timerMinutes = if (BaseReadAloudService.timeMinute > 0) {
            BaseReadAloudService.timeMinute
        } else {
            AppConfig.ttsTimer
        }
        ttsSpeed = AppConfig.ttsSpeechRate
        followSys = requireContext().getPrefBoolean("ttsFollowSys", true)
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val sheetPalette = ReaderSheetStyle.resolve(requireContext())
                val textColor = Color(sheetPalette.textColor)
                val style = rememberAppDialogStyle()
                val dialogPalette = style.toMiuixPalette()
                val shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(sheetPalette.surface), shape)
                        .border(1.dp, Color(sheetPalette.stroke), shape)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    // 播放控制
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.previous_chapter),
                            modifier = Modifier
                                .clickable {
                                    ReadBook.moveToPrevChapter(
                                        upContent = true,
                                        toLast = false,
                                        fromReadAloud = BaseReadAloudService.isRun
                                    )
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            color = textColor,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        SheetIconButton(
                            iconRes = R.drawable.ic_skip_previous,
                            contentDescription = stringResource(R.string.prev_sentence),
                            tint = textColor,
                            onClick = { ReadAloud.prevParagraph(requireContext()) }
                        )
                        SheetIconButton(
                            iconRes = if (paused) R.drawable.ic_play_24dp else R.drawable.ic_pause_24dp,
                            contentDescription = stringResource(
                                if (paused) R.string.audio_play else R.string.pause
                            ),
                            tint = textColor,
                            onClick = { callBack?.onClickReadAloud() }
                        )
                        SheetIconButton(
                            iconRes = R.drawable.ic_stop_black_24dp,
                            contentDescription = stringResource(R.string.stop),
                            tint = textColor,
                            onClick = {
                                ReadAloud.stop(requireContext())
                                dismissAllowingStateLoss()
                            }
                        )
                        SheetIconButton(
                            iconRes = R.drawable.ic_skip_next,
                            contentDescription = stringResource(R.string.next_sentence),
                            tint = textColor,
                            onClick = { ReadAloud.nextParagraph(requireContext()) }
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = stringResource(R.string.next_chapter),
                            modifier = Modifier
                                .clickable {
                                    ReadBook.moveToNextChapter(
                                        true,
                                        fromReadAloud = BaseReadAloudService.isRun
                                    )
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            color = textColor,
                            fontSize = 14.sp
                        )
                    }
                    // 定时
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SheetIconButton(
                            iconRes = R.drawable.ic_time_add_24dp,
                            contentDescription = stringResource(R.string.set_timer),
                            tint = textColor,
                            onClick = {
                                AppConfig.ttsTimer = timerMinutes
                                toastOnUi("保存设定时间成功！")
                            }
                        )
                        LegadoMiuixSlider(
                            value = timerMinutes.toFloat(),
                            onValueChange = {
                                timerMinutes = it.toInt().coerceIn(0, 180)
                            },
                            palette = dialogPalette,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                            valueRange = 0f..180f,
                            onValueChangeFinished = {
                                ReadAloud.setTimer(requireContext(), timerMinutes)
                            }
                        )
                        Text(
                            text = requireContext().getString(R.string.timer_m, timerMinutes),
                            modifier = Modifier
                                .clickable {
                                    val times = intArrayOf(0, 5, 10, 15, 30, 60, 90, 180)
                                    val timeKeys = times.map { "$it 分钟" }
                                    showComposeChoiceListDialog("设定时间", timeKeys) { index ->
                                        times.getOrNull(index)?.let { time ->
                                            timerMinutes = time
                                            ReadAloud.setTimer(requireContext(), time)
                                        }
                                    }
                                }
                                .padding(8.dp),
                            color = textColor,
                            fontSize = 14.sp
                        )
                    }
                    // 语速
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.read_aloud_speed),
                            color = textColor,
                            fontSize = 14.sp
                        )
                        if (!followSys) {
                            Text(
                                text = ((ttsSpeed + 5) / 10f).toString(),
                                modifier = Modifier.padding(start = 3.dp),
                                color = textColor,
                                fontSize = 14.sp
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = stringResource(R.string.flow_sys),
                            color = textColor,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        LegadoMiuixSwitch(
                            checked = followSys,
                            onCheckedChange = { checked ->
                                followSys = checked
                                AppConfig.ttsFlowSys = checked
                                requireContext().putPrefBoolean("ttsFollowSys", checked)
                                upTtsSpeechRate()
                            },
                            palette = dialogPalette
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SheetIconButton(
                            iconRes = R.drawable.ic_reduce,
                            contentDescription = stringResource(R.string.tts_speech_reduce),
                            tint = textColor,
                            enabled = !followSys,
                            onClick = {
                                ttsSpeed = (ttsSpeed - 1).coerceAtLeast(0)
                                AppConfig.ttsSpeechRate = ttsSpeed
                                upTtsSpeechRate()
                            }
                        )
                        LegadoMiuixSlider(
                            value = ttsSpeed.toFloat(),
                            onValueChange = {
                                ttsSpeed = it.toInt().coerceIn(0, 45)
                            },
                            palette = dialogPalette,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                            valueRange = 0f..45f,
                            enabled = !followSys,
                            onValueChangeFinished = {
                                AppConfig.ttsSpeechRate = ttsSpeed
                                upTtsSpeechRate()
                            }
                        )
                        SheetIconButton(
                            iconRes = R.drawable.ic_add,
                            contentDescription = stringResource(R.string.tts_speech_add),
                            tint = textColor,
                            enabled = !followSys,
                            onClick = {
                                ttsSpeed = (ttsSpeed + 1).coerceAtMost(45)
                                AppConfig.ttsSpeechRate = ttsSpeed
                                upTtsSpeechRate()
                            }
                        )
                    }
                    // 功能入口
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SheetAction(
                            iconRes = R.drawable.ic_toc,
                            label = stringResource(R.string.chapter_list),
                            tint = textColor,
                            onClick = { callBack?.openChapterList() }
                        )
                        SheetAction(
                            iconRes = R.drawable.ic_menu,
                            label = stringResource(R.string.main_menu),
                            tint = textColor,
                            onClick = {
                                callBack?.showMenuBar()
                                dismissAllowingStateLoss()
                            }
                        )
                        SheetAction(
                            iconRes = R.drawable.ic_visibility_off,
                            label = stringResource(R.string.to_backstage),
                            tint = textColor,
                            onClick = { callBack?.finish() }
                        )
                        SheetAction(
                            iconRes = R.drawable.ic_settings,
                            label = stringResource(R.string.setting),
                            tint = textColor,
                            onClick = {
                                ReadAloudConfigDialog().show(
                                    childFragmentManager,
                                    "readAloudConfigDialog"
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    private fun upTtsSpeechRate() {
        ReadAloud.upTtsSpeechRate(requireContext())
        if (!BaseReadAloudService.pause) {
            ReadAloud.pause(requireContext())
            ReadAloud.resume(requireContext())
        }
    }

    interface CallBack {
        fun showMenuBar()
        fun openChapterList()
        fun onClickReadAloud()
        fun finish()
    }
}

@Composable
private fun SheetIconButton(
    iconRes: Int,
    contentDescription: String,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    IconButton(
        onClick = { if (enabled) onClick() },
        enabled = enabled,
        modifier = Modifier.size(40.dp)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint.copy(alpha = if (enabled) 1f else 0.4f),
            modifier = Modifier.size(26.dp)
        )
    }
}

@Composable
private fun SheetAction(
    iconRes: Int,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
