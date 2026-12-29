package com.kite.ledger

import com.kite.ledger.data.CaptureRuleState
import com.kite.ledger.data.NotificationParser
import com.kite.ledger.data.RecordDirection
import com.kite.ledger.data.RecordSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationParserTest {

  @Test
  fun parseWeChatExpense() {
    val rec = NotificationParser.parse(
      packageName = "com.tencent.mm",
      title = "微信支付",
      text = "你已向 麦当劳 付款 ¥32.50，零钱扣款",
      timestampMillis = 1_767_000_000_000L,
    )
    assertNotNull(rec)
    assertEquals(RecordSource.WeChat, rec!!.source)
    assertEquals(RecordDirection.Expense, rec.direction)
    assertEquals(32.50, rec.amount, 0.001)
    assertEquals("CNY", rec.currency)
    assertEquals("麦当劳", rec.counterparty)
    assertEquals("餐饮", rec.category)
    assertFalse(rec.needsReview)
  }

  @Test
  fun parseAlipayTransportExpense() {
    val rec = NotificationParser.parse(
      packageName = "com.eg.android.AlipayGphone",
      title = "支付宝交易提醒",
      text = "向 滴滴出行 成功付款 24.80元",
      timestampMillis = 1_767_000_000_000L,
    )
    assertNotNull(rec)
    assertEquals(RecordSource.Alipay, rec!!.source)
    assertEquals(RecordDirection.Expense, rec.direction)
    assertEquals(24.80, rec.amount, 0.001)
    assertEquals("交通", rec.category)
  }

  @Test
  fun parseAlipayIncome() {
    val rec = NotificationParser.parse(
      packageName = "com.eg.android.AlipayGphone",
      title = "支付宝",
      text = "收款到账 1200.00元",
      timestampMillis = 1_767_000_000_000L,
    )
    assertNotNull(rec)
    assertEquals(RecordDirection.Income, rec!!.direction)
    assertEquals(1200.00, rec.amount, 0.001)
    assertFalse(rec.needsReview)
  }

  @Test
  fun parseSubscriptionUsd() {
    val rec = NotificationParser.parse(
      packageName = "com.android.vending",
      title = "Google Play",
      text = "订阅自动续费 US$20.00",
      timestampMillis = 1_767_000_000_000L,
    )
    assertNotNull(rec)
    assertEquals(RecordSource.AppStore, rec!!.source)
    assertEquals(RecordDirection.Subscription, rec.direction)
    assertEquals("USD", rec.currency)
    assertEquals(20.00, rec.amount, 0.001)
  }

  @Test
  fun flagLargeExpenseForReview() {
    val rec = NotificationParser.parse(
      packageName = "com.tencent.mm",
      title = "微信支付",
      text = "腾讯云 自动扣费 ¥328.00",
      timestampMillis = 1_767_000_000_000L,
      rules = CaptureRuleState(largeAmountConfirmThreshold = 300.0),
    )
    assertNotNull(rec)
    assertTrue(rec!!.needsReview)
  }

  @Test
  fun ignoreNonPaymentNotification() {
    val rec = NotificationParser.parse(
      packageName = "com.tencent.mm",
      title = "张三",
      text = "晚上一起去吃饭吗？",
      timestampMillis = 1_767_000_000_000L,
    )
    assertNull(rec)
  }

  @Test
  fun stableDedupKeyInsideFiveMinutes() {
    val base = 1_767_000_000_000L
    val a = NotificationParser.parse("com.tencent.mm", "微信支付", "向 瑞幸咖啡 付款 ¥18.00", base)
    val b = NotificationParser.parse("com.tencent.mm", "微信支付", "向 瑞幸咖啡 付款 ¥18.00", base + 60_000L)
    assertNotNull(a)
    assertNotNull(b)
    assertEquals(a!!.dedupKey, b!!.dedupKey)
  }
}
