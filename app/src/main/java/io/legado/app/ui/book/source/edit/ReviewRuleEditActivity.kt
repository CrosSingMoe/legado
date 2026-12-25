package io.legado.app.ui.book.source.edit

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.rule.ReviewRule
import io.legado.app.ui.widget.compose.AppDialogSwitchRow
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.composeRootInsets
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 段评规则编辑页（独立页面）。
 *
 * 按「段评统计 / 段评详情 / 子评论」分组；顶部胶囊快捷导航可直接跳到对应子项。
 */
class ReviewRuleEditActivity : BaseActivity<ComposeRootBinding>() {

    override val binding by lazy { ComposeRootBinding(this) }

    private var source: BookSource? = null
    private var rule by mutableStateOf(ReviewRule())
    private var loaded by mutableStateOf(false)

    private data class FieldRow(
        val label: String,
        val get: (ReviewRule) -> String?,
        val set: (ReviewRule, String) -> ReviewRule
    )

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        val sourceUrl = intent.getStringExtra("sourceUrl")
        if (sourceUrl.isNullOrBlank()) {
            toastOnUi(R.string.non_null_name_url)
            finish()
            return
        }
        initComposeContent()
        lifecycleScope.launch {
            source = withContext(Dispatchers.IO) { appDb.bookSourceDao.getBookSource(sourceUrl) }
            rule = source?.ruleReview ?: ReviewRule()
            loaded = true
        }
    }

    private fun save() {
        val src = source ?: return
        val newRule = rule
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                src.ruleReview = newRule
                appDb.bookSourceDao.insert(src)
            }
            setResult(Activity.RESULT_OK, Intent().putExtra("reviewRule", newRule))
            finish()
        }
    }

    private fun initComposeContent() {
        binding.setContent {
            val palette = rememberAppManagementPalette()
            val settings = palette.settings
            val summaryFields = listOf(
                FieldRow(
                    stringResource(R.string.review_rule_summary_url),
                    { it.reviewSummaryUrl },
                    { r, v -> r.copy(reviewSummaryUrl = v.ifBlank { null }) }
                ),
                FieldRow(
                    stringResource(R.string.review_rule_summary_list),
                    { it.summaryListRule },
                    { r, v -> r.copy(summaryListRule = v.ifBlank { null }) }
                ),
                FieldRow(
                    stringResource(R.string.review_rule_summary_paragraph_index),
                    { it.summaryParagraphIndexRule },
                    { r, v -> r.copy(summaryParagraphIndexRule = v.ifBlank { null }) }
                ),
                FieldRow(
                    stringResource(R.string.review_rule_summary_paragraph_data),
                    { it.summaryParagraphDataRule },
                    { r, v -> r.copy(summaryParagraphDataRule = v.ifBlank { null }) }
                ),
                FieldRow(
                    stringResource(R.string.review_rule_summary_count),
                    { it.summaryCountRule },
                    { r, v -> r.copy(summaryCountRule = v.ifBlank { null }) }
                )
            )
            val detailFields = listOf(
                FieldRow(
                    stringResource(R.string.review_rule_detail_url),
                    { it.reviewDetailUrl },
                    { r, v -> r.copy(reviewDetailUrl = v.ifBlank { null }) }
                ),
                FieldRow(
                    stringResource(R.string.review_rule_detail_next_url),
                    { it.reviewDetailNextPageUrl },
                    { r, v -> r.copy(reviewDetailNextPageUrl = v.ifBlank { null }) }
                ),
                FieldRow(
                    stringResource(R.string.review_rule_detail_list),
                    { it.detailListRule },
                    { r, v -> r.copy(detailListRule = v.ifBlank { null }) }
                ),
                FieldRow(
                    stringResource(R.string.review_rule_detail_id),
                    { it.detailIdRule },
                    { r, v -> r.copy(detailIdRule = v.ifBlank { null }) }
                ),
                FieldRow(
                    stringResource(R.string.review_rule_detail_avatar),
                    { it.detailAvatarRule },
                    { r, v -> r.copy(detailAvatarRule = v.ifBlank { null }) }
                ),
                FieldRow(
                    stringResource(R.string.review_rule_detail_name),
                    { it.detailNameRule },
                    { r, v -> r.copy(detailNameRule = v.ifBlank { null }) }
                ),
                FieldRow(
                    stringResource(R.string.review_rule_detail_badge),
                    { it.detailBadgeRule },
                    { r, v -> r.copy(detailBadgeRule = v.ifBlank { null }) }
                ),
                FieldRow(
                    stringResource(R.string.review_rule_detail_content),
                    { it.detailContentRule },
                    { r, v -> r.copy(detailContentRule = v.ifBlank { null }) }
                )
            )
            val replyFields = listOf(
                FieldRow(
                    stringResource(R.string.review_rule_reply_list),
                    { it.replyListRule },
                    { r, v -> r.copy(replyListRule = v.ifBlank { null }) }
                ),
                FieldRow(
                    stringResource(R.string.review_rule_reply_id),
                    { it.replyIdRule },
                    { r, v -> r.copy(replyIdRule = v.ifBlank { null }) }
                ),
                FieldRow(
                    stringResource(R.string.review_rule_reply_avatar),
                    { it.replyAvatarRule },
                    { r, v -> r.copy(replyAvatarRule = v.ifBlank { null }) }
                ),
                FieldRow(
                    stringResource(R.string.review_rule_reply_name),
                    { it.replyNameRule },
                    { r, v -> r.copy(replyNameRule = v.ifBlank { null }) }
                ),
                FieldRow(
                    stringResource(R.string.review_rule_reply_badge),
                    { it.replyBadgeRule },
                    { r, v -> r.copy(replyBadgeRule = v.ifBlank { null }) }
                ),
                FieldRow(
                    stringResource(R.string.review_rule_reply_content),
                    { it.replyContentRule },
                    { r, v -> r.copy(replyContentRule = v.ifBlank { null }) }
                )
            )

            val listState = rememberLazyListState()
            val scope = rememberCoroutineScope()
            var selectedPill by remember { mutableIntStateOf(0) }
            // 列表项下标：0=开关，1=统计标题，2..6=统计字段，7=详情标题，8..15=详情字段，16=子评论标题，17..22=子评论字段
            val pills = listOf(
                stringResource(R.string.review_rule_summary_url) to 2,
                stringResource(R.string.review_rule_summary_list) to 3,
                stringResource(R.string.review_rule_summary_paragraph_index) to 4,
                stringResource(R.string.review_rule_summary_count) to 6
            )
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = settings.primaryText,
                unfocusedTextColor = settings.primaryText,
                focusedContainerColor = androidx.compose.ui.graphics.Color(settings.row),
                unfocusedContainerColor = androidx.compose.ui.graphics.Color(settings.row),
                cursorColor = settings.accent,
                focusedBorderColor = settings.accent,
                unfocusedBorderColor = settings.divider
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .composeRootInsets()
                    .background(settings.page)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { finish() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.back),
                            tint = settings.primaryText
                        )
                    }
                    Text(
                        text = stringResource(R.string.review_rule_title),
                        modifier = Modifier.weight(1f),
                        color = settings.primaryText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    LegadoMiuixActionButton(
                        text = stringResource(R.string.action_save),
                        palette = palette.miuix,
                        primary = true,
                        onClick = { save() }
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pills.forEachIndexed { index, (label, target) ->
                        val selected = index == selectedPill
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) {
                                settings.accent.copy(alpha = 0.18f)
                            } else {
                                androidx.compose.ui.graphics.Color(settings.row)
                            },
                            contentColor = if (selected) settings.accent else settings.primaryText,
                            onClick = {
                                selectedPill = index
                                scope.launch { listState.animateScrollToItem(target) }
                            }
                        ) {
                            Text(
                                text = label,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                fontSize = 13.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (!loaded) {
                    Text(
                        text = stringResource(R.string.loading),
                        modifier = Modifier.padding(24.dp),
                        color = settings.secondaryText
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 6.dp,
                            bottom = 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "enable") {
                            AppDialogSwitchRow(
                                text = stringResource(R.string.review_rule_enable),
                                checked = rule.enabled,
                                onCheckedChange = { rule = rule.copy(enabled = it) }
                            )
                        }
                        item(key = "summary_title") {
                            SectionTitle(stringResource(R.string.review_rule_summary_section))
                        }
                        items(summaryFields, key = { it.label }) { field ->
                            RuleField(
                                field = field,
                                rule = rule,
                                colors = fieldColors,
                                onRuleChange = { rule = it }
                            )
                        }
                        item(key = "detail_title") {
                            SectionTitle(stringResource(R.string.review_rule_detail_section))
                        }
                        items(detailFields, key = { it.label }) { field ->
                            RuleField(
                                field = field,
                                rule = rule,
                                colors = fieldColors,
                                onRuleChange = { rule = it }
                            )
                        }
                        item(key = "reply_title") {
                            SectionTitle(stringResource(R.string.review_rule_reply_section))
                        }
                        items(replyFields, key = { it.label }) { field ->
                            RuleField(
                                field = field,
                                rule = rule,
                                colors = fieldColors,
                                onRuleChange = { rule = it }
                            )
                        }
                        item(key = "help") {
                            Text(
                                text = stringResource(R.string.review_rule_help),
                                color = settings.secondaryText,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun SectionTitle(text: String) {
        val palette = rememberAppManagementPalette()
        Text(
            text = text,
            modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
            color = palette.settings.accent,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
    }

    @Composable
    private fun RuleField(
        field: FieldRow,
        rule: ReviewRule,
        colors: androidx.compose.material3.TextFieldColors,
        onRuleChange: (ReviewRule) -> Unit
    ) {
        val value = field.get(rule).orEmpty()
        OutlinedTextField(
            value = value,
            onValueChange = { onRuleChange(field.set(rule, it)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = false,
            minLines = 1,
            maxLines = 3,
            label = { Text(field.label) },
            shape = RoundedCornerShape(10.dp),
            colors = colors
        )
    }
}
