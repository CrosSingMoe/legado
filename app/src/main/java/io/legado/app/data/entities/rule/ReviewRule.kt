package io.legado.app.data.entities.rule

import android.os.Parcelable
import com.google.gson.JsonDeserializer
import io.legado.app.utils.INITIAL_GSON
import kotlinx.parcelize.Parcelize

/**
 * 段评（本章说）规则。
 *
 * 结构参考 阅读T：统计（章节加载后拿每段评论数）+ 详情（点图标拿评论列表）+ 子评论。
 * 旧字段保留，便于老书源兼容。
 */
@Parcelize
data class ReviewRule(
    // 是否启用段评
    var enabled: Boolean = false,

    // ===== 段评统计（章节加载后请求，返回每段的评论数）=====
    var reviewSummaryUrl: String? = null,
    var summaryListRule: String? = null,
    var summaryParagraphIndexRule: String? = null,
    var summaryParagraphDataRule: String? = null,
    var summaryCountRule: String? = null,

    // ===== 段评详情（点气泡后请求，支持 paraIndex / paraData 变量）=====
    var reviewDetailUrl: String? = null,
    var reviewDetailNextPageUrl: String? = null,
    var detailListRule: String? = null,
    var detailIdRule: String? = null,
    var detailAvatarRule: String? = null,
    var detailNameRule: String? = null,
    var detailBadgeRule: String? = null,
    var detailContentRule: String? = null,

    // ===== 子评论 =====
    var replyListRule: String? = null,
    var replyIdRule: String? = null,
    var replyAvatarRule: String? = null,
    var replyNameRule: String? = null,
    var replyBadgeRule: String? = null,
    var replyContentRule: String? = null,

    // ===== 老字段（兼容）=====
    var reviewUrl: String? = null,
    var avatarRule: String? = null,
    var contentRule: String? = null,
    var postTimeRule: String? = null,
    var reviewQuoteUrl: String? = null,
    var voteUpUrl: String? = null,
    var voteDownUrl: String? = null,
    var postReviewUrl: String? = null,
    var postQuoteUrl: String? = null,
    var deleteUrl: String? = null,
) : Parcelable {

    companion object {

        val jsonDeserializer = JsonDeserializer<ReviewRule?> { json, _, _ ->
            when {
                json.isJsonObject -> INITIAL_GSON.fromJson(json, ReviewRule::class.java)
                json.isJsonPrimitive -> INITIAL_GSON.fromJson(json.asString, ReviewRule::class.java)
                else -> null
            }
        }

    }

}
