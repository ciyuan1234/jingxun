package com.kite.ledger.data

import java.security.MessageDigest
import kotlin.math.abs

/**
 * 纯本地通知分类与关键信息提取器（零联网）：
 * 1) 自定义忽略词 / 营销噪音 -> Noise（只计数，不打扰）
 * 2) 验证码 -> 提取 4~8 位数字，支持一键复制
 * 3) 取件码 -> 提取驿站/柜号取件码，支持一键复制与已取勾选
 * 4) 扣款与订阅 -> 复用 NotificationParser 提取金额与商户
 * 5) 出行与日程 -> 匹配高铁/航班/检票/预约/截止提醒
 */
object SmartNotificationParser {
  private val otpKeywords = listOf("验证码", "动态码", "校验码", "确认码", "verification code", "otp", "security code")
  private val otpCodeRegex = Regex("""(?<!\d)(\d{4,8})(?!\d)""")

  private val pickupKeywords = listOf("取件码", "取货码", "提货码", "驿站", "丰巢", "菜鸟", "快递柜", "兔喜", "凭码取")
  private val pickupCodeRegex = Regex("""(?:取件码|取货码|提货码|凭码取[件货]?|取件号)[：:\s为是]*([A-Za-z0-9][A-Za-z0-9\-]{2,14})""")
  private val pickupStationRegex = Regex("""(菜鸟驿站|丰巢快递柜|丰巢|妈妈驿站|兔喜生活|京东快递|顺丰速运|极兔驿站|中通快递|圆通快递|韵达快递)""")

  private val scheduleKeywords = listOf("高铁", "动车", "车次", "航班", "登机", "检票", "值机", "预约", "挂号", "会议", "面试", "截止", "开考")
  private val builtInNoiseKeywords = listOf("广告", "促销", "大促", "领券", "抢购", "直播间", "推荐商品", "立即下单", "享折上折", "抽奖")

  private val appLabelMap = mapOf(
    "com.tencent.mm" to "微信",
    "com.eg.android.AlipayGphone" to "支付宝",
    "com.android.vending" to "Google Play",
    "com.android.mms" to "短信",
    "com.google.android.apps.messaging" to "信息",
  )

  fun parse(
    packageName: String,
    title: String,
    text: String,
    timestampMillis: Long,
    rules: DigestRules = DigestRules(),
  ): DigestItem? {
    val cleanTitle = title.trim()
    val cleanText = text.trim()
    val combined = listOf(cleanTitle, cleanText).filter { it.isNotEmpty() }.joinToString(" ")
    if (combined.isBlank()) return null

    val sourceApp = appLabelMap[packageName] ?: cleanTitle.ifBlank { "系统通知" }

    // 1. 黑名单 / 营销噪音优先拦截
    if (rules.ignoreList.any { combined.contains(it, ignoreCase = true) } ||
      builtInNoiseKeywords.any { combined.contains(it, ignoreCase = true) }
    ) {
      return DigestItem(
        id = "noise_${abs(timestampMillis % 1_000_000)}",
        kind = DigestKind.Noise,
        title = cleanTitle.ifBlank { sourceApp },
        subtitle = cleanText.take(60),
        sourceApp = sourceApp,
        timestampMillis = timestampMillis,
        rawText = combined.take(240),
        dedupKey = sha256("noise|$packageName|$combined|${timestampMillis / 60_000L}"),
      )
    }

    // 2. 验证码
    if (rules.extractOtp && otpKeywords.any { combined.contains(it, ignoreCase = true) }) {
      val code = otpCodeRegex.find(combined)?.groupValues?.getOrNull(1)
      if (!code.isNullOrBlank()) {
        val bucket = timestampMillis / (2 * 60_000L)
        val key = sha256("otp|$code|$bucket")
        return DigestItem(
          id = "otp_${key.take(12)}",
          kind = DigestKind.Otp,
          title = cleanTitle.ifBlank { "验证码" },
          subtitle = "10 分钟内有效，点右侧复制",
          highlightValue = code,
          sourceApp = sourceApp,
          timestampMillis = timestampMillis,
          rawText = combined.take(240),
          dedupKey = key,
        )
      }
    }

    // 3. 取件码
    if (rules.extractPickup && pickupKeywords.any { combined.contains(it, ignoreCase = true) }) {
      val code = pickupCodeRegex.find(combined)?.groupValues?.getOrNull(1)?.trim()
        ?: Regex("""(?<!\d)(\d{1,3}-\d{1,3}-\d{2,6})(?!\d)""").find(combined)?.groupValues?.getOrNull(1)
      if (!code.isNullOrBlank()) {
        val station = pickupStationRegex.find(combined)?.groupValues?.getOrNull(1) ?: "快递代收"
        val key = sha256("pickup|$code|$station")
        return DigestItem(
          id = "pk_${key.take(12)}",
          kind = DigestKind.Pickup,
          title = station,
          subtitle = "凭码取件",
          highlightValue = code,
          sourceApp = sourceApp,
          timestampMillis = timestampMillis,
          rawText = combined.take(240),
          dedupKey = key,
        )
      }
    }

    // 4. 扣款 / 订阅 / 收款（复用已验证的 NotificationParser）
    if (rules.extractPayment) {
      val pay = NotificationParser.parse(packageName, cleanTitle, cleanText, timestampMillis)
      if (pay != null) {
        val symbol = when (pay.currency) {
          "USD" -> "$"
          "HKD" -> "HK$"
          else -> "¥"
        }
        val sign = if (pay.direction == RecordDirection.Income) "+" else "-"
        val value = "$sign$symbol${"%.2f".format(pay.amount)}"
        return DigestItem(
          id = "pay_${pay.dedupKey.take(12)}",
          kind = DigestKind.Payment,
          title = pay.title,
          subtitle = "${pay.source.label} ${pay.category}",
          highlightValue = value,
          sourceApp = pay.source.label,
          timestampMillis = timestampMillis,
          rawText = combined.take(240),
          dedupKey = pay.dedupKey,
        )
      }
    }

    // 5. 重要日程 / 出行
    if (rules.extractSchedule && scheduleKeywords.any { combined.contains(it, ignoreCase = true) }) {
      val key = sha256("sch|$packageName|${cleanTitle.take(18)}|${cleanText.take(36)}")
      return DigestItem(
        id = "sch_${key.take(12)}",
        kind = DigestKind.Schedule,
        title = cleanTitle.ifBlank { "重要提醒" },
        subtitle = cleanText.take(56),
        highlightValue = "提醒",
        sourceApp = sourceApp,
        timestampMillis = timestampMillis,
        rawText = combined.take(240),
        dedupKey = key,
      )
    }

    // 其他未命中关键类别的普通通知，静默归入已降噪计数
    return DigestItem(
      id = "noise_${abs(timestampMillis % 1_000_000)}",
      kind = DigestKind.Noise,
      title = cleanTitle.ifBlank { sourceApp },
      subtitle = cleanText.take(60),
      sourceApp = sourceApp,
      timestampMillis = timestampMillis,
      rawText = combined.take(240),
      dedupKey = sha256("other|$packageName|${combined.take(40)}|${timestampMillis / 60_000L}"),
    )
  }

  private fun sha256(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
  }
}
