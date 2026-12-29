package com.kite.ledger.data

import java.security.MessageDigest
import kotlin.math.abs

/**
 * 纯本地正则解析器：仅在设备端内存提取微信/支付宝/应用订阅/银行扣款通知。
 * 不发起任何网络请求，不上传任何原文。
 */
object NotificationParser {
  private val knownPackages = mapOf(
    "com.tencent.mm" to RecordSource.WeChat,
    "com.eg.android.AlipayGphone" to RecordSource.Alipay,
    "com.android.vending" to RecordSource.AppStore,
  )

  private val subscriptionKeywords = listOf(
    "订阅", "自动续费", "连续包月", "连续包年", "续费", "会员", "iCloud", "Google Play", "Spotify", "YouTube", "ChatGPT", "Claude", "Apple", "云服务", "月租",
  )

  private val expenseKeywords = listOf(
    "付款", "支付", "扣款", "消费", "支出", "已付", "已支付", "账单", "还款", "代扣", "扣费", "下单", "转账给", "向", "成功付款", "自动扣款",
  )

  private val incomeKeywords = listOf(
    "收款", "到账", "转入", "退款", "已退回", "红包", "转账给你", "入账", "工资", "收益",
  )

  private val currencyAmountPatterns = listOf(
    Regex("""(?:¥|￥|RMB\s*|CNY\s*|人民币\s*)([0-9]+(?:,[0-9]{3})*(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE),
    Regex("""(?:HK\$|US\$|\$|USD\s*|HKD\s*)([0-9]+(?:,[0-9]{3})*(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE),
    Regex("""([0-9]+(?:,[0-9]{3})*(?:\.[0-9]{1,2})?)\s*(?:元|块|人民币)"""),
  )

  private val merchantPatterns = listOf(
    Regex("""(?:向|在|给)\s*([^\s，,。：:¥￥元]{2,20}?)\s*(?:付款|支付|消费|转账|下单|续费|扣款)"""),
    Regex("""(?:商户|商家|收款方|交易对象|扣费项目|订阅项目|商品)[：:\s]+([^\s，,。；;]{2,24})"""),
    Regex("""已成功(?:支付|扣款|续费)[^0-9¥￥$]*?([A-Za-z0-9\u4e00-\u9fa5·\-_]{2,20})"""),
  )

  fun parse(
    packageName: String,
    title: String,
    text: String,
    timestampMillis: Long,
    rules: CaptureRuleState = CaptureRuleState(),
  ): LedgerRecord? {
    val cleanTitle = title.trim()
    val cleanText = text.trim()
    val combined = listOf(cleanTitle, cleanText).filter { it.isNotEmpty() }.joinToString(" ")
    if (combined.isBlank()) return null

    val source = resolveSource(packageName, combined, rules) ?: return null

    val keywordSurface = combined
      .replace("支付宝", "")
      .replace("微信支付", "")

    val hasSubscriptionWord = subscriptionKeywords.any { keywordSurface.contains(it, ignoreCase = true) }
    val hasExpenseWord = expenseKeywords.any { keywordSurface.contains(it, ignoreCase = true) }
    val hasIncomeWord = incomeKeywords.any { keywordSurface.contains(it, ignoreCase = true) }

    if (!hasSubscriptionWord && !hasExpenseWord && !hasIncomeWord) {
      return null
    }

    val (amount, currency) = extractAmount(combined) ?: return null
    if (amount <= 0.0) return null

    val direction = when {
      hasSubscriptionWord && !hasIncomeWord -> RecordDirection.Subscription
      hasIncomeWord -> RecordDirection.Income
      else -> RecordDirection.Expense
    }

    val counterparty = extractCounterparty(combined, cleanTitle, source)
    val category = inferCategory(combined, direction)
    val displayTitle = buildDisplayTitle(direction, counterparty, source)

    // 5 分钟窗口去重，避免微信/支付宝更新同一条通知导致重复记账
    val timeBucket = timestampMillis / (5 * 60 * 1000L)
    val dedupKey = sha256("${source.packageName}|$direction|$currency|${"%.2f".format(amount)}|$counterparty|$timeBucket")

    val needsReview = direction != RecordDirection.Income &&
      rules.largeAmountConfirmThreshold > 0 &&
      amount >= rules.largeAmountConfirmThreshold

    return LedgerRecord(
      id = "n_${dedupKey.take(12)}_${abs(timestampMillis % 10000)}",
      title = displayTitle,
      amount = amount,
      currency = currency,
      direction = direction,
      source = source,
      counterparty = counterparty,
      category = category,
      timestampMillis = timestampMillis,
      rawSnippet = combined.take(120),
      dedupKey = dedupKey,
      isAutoCaptured = true,
      needsReview = needsReview,
    )
  }

  private fun resolveSource(
    packageName: String,
    combined: String,
    rules: CaptureRuleState,
  ): RecordSource? {
    val mapped = knownPackages[packageName]
    return when (mapped) {
      RecordSource.WeChat -> if (rules.watchWeChat) RecordSource.WeChat else null
      RecordSource.Alipay -> if (rules.watchAlipay) RecordSource.Alipay else null
      RecordSource.AppStore -> if (rules.watchSubscriptions) RecordSource.AppStore else null
      else -> {
        val isSub = subscriptionKeywords.any { combined.contains(it, ignoreCase = true) }
        val isPay = expenseKeywords.any { combined.contains(it, ignoreCase = true) } ||
          incomeKeywords.any { combined.contains(it, ignoreCase = true) }
        when {
          isSub && rules.watchSubscriptions -> RecordSource.AppStore
          isPay && rules.watchOtherPaymentKeywords -> RecordSource.OtherNotify
          else -> null
        }
      }
    }
  }

  private fun extractAmount(text: String): Pair<Double, String>? {
    for ((index, regex) in currencyAmountPatterns.withIndex()) {
      val match = regex.find(text) ?: continue
      val rawNumber = match.groupValues[1].replace(",", "")
      val value = rawNumber.toDoubleOrNull() ?: continue
      val currency = when {
        index == 1 && match.value.contains("HK", ignoreCase = true) -> "HKD"
        index == 1 -> "USD"
        else -> "CNY"
      }
      return value to currency
    }
    return null
  }

  private fun extractCounterparty(
    combined: String,
    title: String,
    source: RecordSource,
  ): String {
    for (pattern in merchantPatterns) {
      val found = pattern.find(combined)?.groupValues?.getOrNull(1)?.trim()
      if (!found.isNullOrBlank()) return found
    }
    val cleanedTitle = title
      .replace("微信支付", "")
      .replace("支付宝", "")
      .replace("付款通知", "")
      .replace("支付助手", "")
      .replace("交易提醒", "")
      .trim()
    return cleanedTitle.ifBlank { source.label }
  }

  private fun inferCategory(text: String, direction: RecordDirection): String = when {
    direction == RecordDirection.Subscription -> "订阅续费"
    direction == RecordDirection.Income -> "收款入账"
    listOf("餐", "饭", "咖啡", "奶茶", "外卖", "美团", "饿了么", "瑞幸", "星巴克", "肯德基", "麦当劳")
      .any { text.contains(it, ignoreCase = true) } -> "餐饮"
    listOf("打车", "滴滴", "地铁", "公交", "高铁", "火车", "机票", "加油", "停车")
      .any { text.contains(it, ignoreCase = true) } -> "交通"
    listOf("电费", "水费", "燃气", "宽带", "话费", "房租", "信用卡", "还款")
      .any { text.contains(it, ignoreCase = true) } -> "账单"
    listOf("超市", "淘宝", "京东", "拼多多", "便利店", "购物")
      .any { text.contains(it, ignoreCase = true) } -> "购物"
    listOf("转账", "红包")
      .any { text.contains(it, ignoreCase = true) } -> "转账"
    else -> "日常支出"
  }

  private fun buildDisplayTitle(
    direction: RecordDirection,
    counterparty: String,
    source: RecordSource,
  ): String = when {
    counterparty.isNotBlank() && counterparty != source.label -> counterparty
    direction == RecordDirection.Subscription -> "应用订阅自动续费"
    direction == RecordDirection.Income -> "${source.label}收款"
    else -> "${source.label}扣款"
  }

  private fun sha256(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
  }
}
