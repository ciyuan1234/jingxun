package com.kite.ledger.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.kite.ledger.data.DigestRepository
import com.kite.ledger.data.SmartNotificationParser

/**
 * 纯本地通知降噪与关键信息提取服务（零联网）：
 * - 验证码、取件码、扣款与订阅、日程提醒写入本地 SQLite
 * - 其余营销/低优先级通知只计入降噪数量，不打扰主界面
 */
class PaymentNotificationListenerService : NotificationListenerService() {
  override fun onNotificationPosted(sbn: StatusBarNotification?) {
    val notification = sbn?.notification ?: return
    val packageName = sbn.packageName ?: return
    if (packageName == applicationContext.packageName) return

    val repo = DigestRepository.getInstance(applicationContext)
    val rules = repo.rules.value
    if (!rules.enabled) return

    val extras = notification.extras ?: return
    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
    val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
      ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
      ?: ""

    val item = SmartNotificationParser.parse(
      packageName = packageName,
      title = title,
      text = text,
      timestampMillis = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis(),
      rules = rules,
    ) ?: return

    repo.recordParsed(item)
  }

  companion object {
    fun isPermissionGranted(context: Context): Boolean {
      val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        ?: return false
      val target = ComponentName(context, PaymentNotificationListenerService::class.java).flattenToString()
      return flat.split(":").any { it.equals(target, ignoreCase = true) || it.contains(context.packageName) }
    }
  }
}
