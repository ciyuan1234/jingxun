package com.kite.ledger.data

import androidx.compose.runtime.Immutable

enum class RecordDirection(val label: String) {
  Expense("支出"),
  Income("收入"),
  Subscription("订阅续费"),
}

enum class RecordSource(val label: String, val packageName: String) {
  WeChat("微信", "com.tencent.mm"),
  Alipay("支付宝", "com.eg.android.AlipayGphone"),
  AppStore("订阅", "com.android.vending"),
  OtherNotify("通知", "other"),
  Manual("手动", "manual"),
}

enum class RecordFilter(val label: String) {
  All("全部"),
  NeedsReview("待确认"),
  Subscription("订阅"),
  Income("收入"),
}

enum class AssetBucket(val label: String) {
  Emergency("活期备用金"),
  FixedIncome("稳健固收"),
  LongTerm("长期定投"),
  Flexible("灵活零花"),
}

enum class AllocationPreset(
  val label: String,
  val ratios: Map<AssetBucket, Int>,
) {
  Conservative(
    label = "稳健",
    ratios = mapOf(
      AssetBucket.Emergency to 40,
      AssetBucket.FixedIncome to 40,
      AssetBucket.LongTerm to 15,
      AssetBucket.Flexible to 5,
    ),
  ),
  Balanced(
    label = "均衡",
    ratios = mapOf(
      AssetBucket.Emergency to 25,
      AssetBucket.FixedIncome to 35,
      AssetBucket.LongTerm to 30,
      AssetBucket.Flexible to 10,
    ),
  ),
  Growth(
    label = "进取",
    ratios = mapOf(
      AssetBucket.Emergency to 20,
      AssetBucket.FixedIncome to 20,
      AssetBucket.LongTerm to 50,
      AssetBucket.Flexible to 10,
    ),
  ),
}

enum class AppTab(val label: String) {
  Ledger("账本"),
  Assets("资产"),
  Local("本地"),
}

@Immutable
data class LedgerRecord(
  val id: String,
  val title: String,
  val amount: Double,
  val currency: String = "CNY",
  val direction: RecordDirection,
  val source: RecordSource,
  val counterparty: String,
  val category: String,
  val timestampMillis: Long,
  val rawSnippet: String = "",
  val dedupKey: String = "",
  val isAutoCaptured: Boolean = false,
  val needsReview: Boolean = false,
)

@Immutable
data class AssetAccount(
  val id: String,
  val name: String,
  val institution: String,
  val balance: Double,
  val bucket: AssetBucket,
  val note: String = "",
)

@Immutable
data class AssetPlanState(
  val preset: AllocationPreset = AllocationPreset.Conservative,
  val monthlySurplus: Double = 1500.0,
)

@Immutable
data class CaptureRuleState(
  val watchWeChat: Boolean = true,
  val watchAlipay: Boolean = true,
  val watchSubscriptions: Boolean = true,
  val watchOtherPaymentKeywords: Boolean = true,
  val autoRecordEnabled: Boolean = true,
  val syncBalanceOnRecord: Boolean = true,
  val largeAmountConfirmThreshold: Double = 300.0,
)
