package com.kite.ledger

import com.kite.ledger.data.DigestKind
import com.kite.ledger.data.SmartNotificationParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class SmartNotificationParserTest {
  private val now = 1_767_000_000_000L

  @Test
  fun extractOtpCode() {
    val item = SmartNotificationParser.parse(
      packageName = "com.android.mms",
      title = "支付宝",
      text = "【支付宝】您的验证码是 482916，10 分钟内有效。",
      timestampMillis = now,
    )
    assertNotNull(item)
    assertEquals(DigestKind.Otp, item!!.kind)
    assertEquals("482916", item.highlightValue)
  }

  @Test
  fun extractPickupCodeAndStation() {
    val item = SmartNotificationParser.parse(
      packageName = "com.android.mms",
      title = "快递通知",
      text = "您有一个包裹已到达菜鸟驿站，取件码：3-2-4186，请及时领取。",
      timestampMillis = now,
    )
    assertNotNull(item)
    assertEquals(DigestKind.Pickup, item!!.kind)
    assertEquals("菜鸟驿站", item.title)
    assertEquals("3-2-4186", item.highlightValue)
  }

  @Test
  fun extractPaymentNotification() {
    val item = SmartNotificationParser.parse(
      packageName = "com.tencent.mm",
      title = "微信支付",
      text = "你已向 瑞幸咖啡 付款 ¥18.00",
      timestampMillis = now,
    )
    assertNotNull(item)
    assertEquals(DigestKind.Payment, item!!.kind)
    assertEquals("-¥18.00", item.highlightValue)
  }

  @Test
  fun extractScheduleNotification() {
    val item = SmartNotificationParser.parse(
      packageName = "com.MobileTicket",
      title = "铁路 12306",
      text = "G1024 次列车 08:30 发车，检票口 5B。",
      timestampMillis = now,
    )
    assertNotNull(item)
    assertEquals(DigestKind.Schedule, item!!.kind)
  }

  @Test
  fun filterMarketingNoise() {
    val item = SmartNotificationParser.parse(
      packageName = "com.taobao.taobao",
      title = "限时特惠",
      text = "满减优惠券大放送，红包雨立即开抢！",
      timestampMillis = now,
    )
    assertNotNull(item)
    assertEquals(DigestKind.Noise, item!!.kind)
  }
}
