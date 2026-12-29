package com.kite.ledger.data

import androidx.compose.runtime.Immutable

enum class DigestKind(val label: String) {
  Otp("验证码"),
  Pickup("取件码"),
  Payment("扣款"),
  Schedule("日程"),
  Noise("已降噪"),
}

enum class DigestFilter(val label: String) {
  All("全部"),
  Otp("验证"),
  Pickup("取件"),
  Payment("扣款"),
  Schedule("日程"),
}

enum class DigestTab(val label: String) {
  Inbox("今天"),
  Rules("规则"),
}

@Immutable
data class DigestItem(
  val id: String,
  val kind: DigestKind,
  val title: String,
  val subtitle: String,
  val highlightValue: String = "", // 验证码 / 取件码 / 金额
  val sourceApp: String,
  val timestampMillis: Long,
  val rawText: String = "",
  val dedupKey: String = "",
  val isDone: Boolean = false,
)

enum class RulePreset(
  val label: String,
  val summary: String,
  val rules: DigestRules,
) {
  Balanced(
    label = "均衡",
    summary = "验证码、取件码、扣款与日程",
    rules = DigestRules(
      enabled = true,
      extractOtp = true,
      extractPickup = true,
      extractPayment = true,
      extractSchedule = true,
      ignoreKeywords = "红包雨,满减,优惠券,秒杀,限时特惠,猜你喜欢,福利",
    ),
  ),
  Minimal(
    label = "极简",
    summary = "仅保留验证码和取件码",
    rules = DigestRules(
      enabled = true,
      extractOtp = true,
      extractPickup = true,
      extractPayment = false,
      extractSchedule = false,
      ignoreKeywords = "红包雨,满减,优惠券,秒杀,限时特惠,猜你喜欢,福利,活动,积分,推荐,直播",
    ),
  ),
  FinanceOnly(
    label = "扣款",
    summary = "仅保留扣款与订阅",
    rules = DigestRules(
      enabled = true,
      extractOtp = false,
      extractPickup = false,
      extractPayment = true,
      extractSchedule = false,
      ignoreKeywords = "红包雨,满减,优惠券,秒杀,限时特惠,收益,积分,广告",
    ),
  ),
  Focus(
    label = "专注",
    summary = "仅保留验证码与重要日程",
    rules = DigestRules(
      enabled = true,
      extractOtp = true,
      extractPickup = false,
      extractPayment = false,
      extractSchedule = true,
      ignoreKeywords = "红包雨,满减,优惠券,秒杀,限时特惠,猜你喜欢,福利,快递,促销,游戏",
    ),
  ),
}

@Immutable
data class DigestRules(
  val enabled: Boolean = true,
  val extractOtp: Boolean = true,
  val extractPickup: Boolean = true,
  val extractPayment: Boolean = true,
  val extractSchedule: Boolean = true,
  val ignoreKeywords: String = "红包雨,满减,优惠券,秒杀,限时特惠,猜你喜欢,福利",
) {
  val ignoreList: List<String>
    get() = ignoreKeywords
      .split(",", "，", "\n", ";", "；")
      .map { it.trim() }
      .filter { it.isNotEmpty() }
}
