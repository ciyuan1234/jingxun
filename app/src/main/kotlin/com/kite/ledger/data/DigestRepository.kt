package com.kite.ledger.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class DigestRepository private constructor(context: Context) {
  private val dbHelper = DigestDbHelper(context.applicationContext)
  private val prefs = context.applicationContext.getSharedPreferences("kite_digest_prefs", Context.MODE_PRIVATE)

  private val _items = MutableStateFlow<List<DigestItem>>(emptyList())
  val items: StateFlow<List<DigestItem>> = _items.asStateFlow()

  private val _noiseCount = MutableStateFlow(prefs.getInt(KEY_NOISE_COUNT, 0))
  val noiseCount: StateFlow<Int> = _noiseCount.asStateFlow()

  private val _rules = MutableStateFlow(loadRules())
  val rules: StateFlow<DigestRules> = _rules.asStateFlow()

  init {
    seedIfFirstRun()
    reloadItems()
  }

  private fun seedIfFirstRun() {
    if (prefs.getBoolean(KEY_SEEDED, false)) return
    val now = System.currentTimeMillis()
    val min = 60_000L
    val hour = 60 * min
    val demos = listOf(
      DigestItem(
        id = "demo_otp",
        kind = DigestKind.Otp,
        title = "支付宝登录验证",
        subtitle = "10 分钟内有效，点右侧复制",
        highlightValue = "482916",
        sourceApp = "短信",
        timestampMillis = now - 3 * min,
        rawText = "【支付宝】您的验证码是 482916，请勿泄露给他人。",
        dedupKey = "demo_otp_key",
      ),
      DigestItem(
        id = "demo_pickup",
        kind = DigestKind.Pickup,
        title = "菜鸟驿站",
        subtitle = "凭码取件，取完可勾选完成",
        highlightValue = "3-2-4186",
        sourceApp = "菜鸟",
        timestampMillis = now - 42 * min,
        rawText = "您有一个包裹已到达菜鸟驿站，取件码 3-2-4186。",
        dedupKey = "demo_pickup_key",
      ),
      DigestItem(
        id = "demo_pay",
        kind = DigestKind.Payment,
        title = "腾讯云自动续费",
        subtitle = "微信支付 订阅续费",
        highlightValue = "-¥328.00",
        sourceApp = "微信",
        timestampMillis = now - 2 * hour,
        rawText = "微信支付：腾讯云自动扣费 ¥328.00",
        dedupKey = "demo_pay_key",
      ),
      DigestItem(
        id = "demo_sch",
        kind = DigestKind.Schedule,
        title = "高铁出行提醒",
        subtitle = "G1024 次列车 08:30 发车，请提前 20 分钟检票",
        highlightValue = "提醒",
        sourceApp = "铁路 12306",
        timestampMillis = now - 4 * hour,
        rawText = "您预订的 G1024 次列车将于明日 08:30 发车，检票口 5B。",
        dedupKey = "demo_sch_key",
      ),
    )
    demos.forEach { insertInternal(it) }
    setNoiseCount(14)
    prefs.edit().putBoolean(KEY_SEEDED, true).apply()
  }

  @Synchronized
  fun reloadItems() {
    val list = mutableListOf<DigestItem>()
    dbHelper.readableDatabase.query(TABLE_ITEMS, null, null, null, null, null, "$COL_TIME DESC").use { c ->
      while (c.moveToNext()) {
        list += DigestItem(
          id = c.getString(c.getColumnIndexOrThrow(COL_ID)),
          kind = runCatching { DigestKind.valueOf(c.getString(c.getColumnIndexOrThrow(COL_KIND))) }
            .getOrDefault(DigestKind.Schedule),
          title = c.getString(c.getColumnIndexOrThrow(COL_TITLE)),
          subtitle = c.getString(c.getColumnIndexOrThrow(COL_SUBTITLE)),
          highlightValue = c.getString(c.getColumnIndexOrThrow(COL_VALUE)),
          sourceApp = c.getString(c.getColumnIndexOrThrow(COL_SOURCE)),
          timestampMillis = c.getLong(c.getColumnIndexOrThrow(COL_TIME)),
          rawText = c.getString(c.getColumnIndexOrThrow(COL_RAW)),
          dedupKey = c.getString(c.getColumnIndexOrThrow(COL_DEDUP)),
          isDone = c.getInt(c.getColumnIndexOrThrow(COL_DONE)) == 1,
        )
      }
    }
    _items.value = list
  }

  @Synchronized
  fun recordParsed(item: DigestItem): Boolean {
    if (item.kind == DigestKind.Noise) {
      setNoiseCount(_noiseCount.value + 1)
      return false
    }
    val added = insertInternal(item)
    if (added) reloadItems()
    return added
  }

  private fun insertInternal(item: DigestItem): Boolean {
    val cv = ContentValues().apply {
      put(COL_ID, item.id)
      put(COL_KIND, item.kind.name)
      put(COL_TITLE, item.title)
      put(COL_SUBTITLE, item.subtitle)
      put(COL_VALUE, item.highlightValue)
      put(COL_SOURCE, item.sourceApp)
      put(COL_TIME, item.timestampMillis)
      put(COL_RAW, item.rawText)
      put(COL_DEDUP, item.dedupKey.ifBlank { item.id })
      put(COL_DONE, if (item.isDone) 1 else 0)
    }
    return dbHelper.writableDatabase.insertWithOnConflict(TABLE_ITEMS, null, cv, SQLiteDatabase.CONFLICT_IGNORE) != -1L
  }

  @Synchronized
  fun toggleDone(itemId: String) {
    val target = _items.value.find { it.id == itemId } ?: return
    val cv = ContentValues().apply { put(COL_DONE, if (target.isDone) 0 else 1) }
    dbHelper.writableDatabase.update(TABLE_ITEMS, cv, "$COL_ID = ?", arrayOf(itemId))
    reloadItems()
  }

  @Synchronized
  fun deleteItem(itemId: String) {
    dbHelper.writableDatabase.delete(TABLE_ITEMS, "$COL_ID = ?", arrayOf(itemId))
    reloadItems()
  }

  @Synchronized
  fun clearDemoData() {
    dbHelper.writableDatabase.delete(TABLE_ITEMS, "$COL_ID LIKE ?", arrayOf("demo_%"))
    setNoiseCount(0)
    reloadItems()
  }

  @Synchronized
  fun updateRules(transform: (DigestRules) -> DigestRules) {
    val next = transform(_rules.value)
    _rules.value = next
    prefs.edit()
      .putBoolean(KEY_ENABLED, next.enabled)
      .putBoolean(KEY_OTP, next.extractOtp)
      .putBoolean(KEY_PICKUP, next.extractPickup)
      .putBoolean(KEY_PAYMENT, next.extractPayment)
      .putBoolean(KEY_SCHEDULE, next.extractSchedule)
      .putString(KEY_IGNORE, next.ignoreKeywords)
      .apply()
  }

  private fun setNoiseCount(value: Int) {
    _noiseCount.value = value
    prefs.edit().putInt(KEY_NOISE_COUNT, value).apply()
  }

  private fun loadRules(): DigestRules = DigestRules(
    enabled = prefs.getBoolean(KEY_ENABLED, true),
    extractOtp = prefs.getBoolean(KEY_OTP, true),
    extractPickup = prefs.getBoolean(KEY_PICKUP, true),
    extractPayment = prefs.getBoolean(KEY_PAYMENT, true),
    extractSchedule = prefs.getBoolean(KEY_SCHEDULE, true),
    ignoreKeywords = prefs.getString(
      KEY_IGNORE,
      "红包雨,满减,优惠券,秒杀,限时特惠,猜你喜欢,福利",
    ).orEmpty(),
  )

  private class DigestDbHelper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
      db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS $TABLE_ITEMS (
          $COL_ID TEXT PRIMARY KEY,
          $COL_KIND TEXT NOT NULL,
          $COL_TITLE TEXT NOT NULL,
          $COL_SUBTITLE TEXT NOT NULL,
          $COL_VALUE TEXT NOT NULL,
          $COL_SOURCE TEXT NOT NULL,
          $COL_TIME INTEGER NOT NULL,
          $COL_RAW TEXT NOT NULL,
          $COL_DEDUP TEXT NOT NULL UNIQUE,
          $COL_DONE INTEGER NOT NULL
        )
        """.trimIndent(),
      )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
  }

  companion object {
    private const val DB_NAME = "kite_digest_local.db"
    private const val TABLE_ITEMS = "digest_items"
    private const val COL_ID = "id"
    private const val COL_KIND = "kind"
    private const val COL_TITLE = "title"
    private const val COL_SUBTITLE = "subtitle"
    private const val COL_VALUE = "highlight_value"
    private const val COL_SOURCE = "source_app"
    private const val COL_TIME = "timestamp_millis"
    private const val COL_RAW = "raw_text"
    private const val COL_DEDUP = "dedup_key"
    private const val COL_DONE = "is_done"

    private const val KEY_SEEDED = "digest_seeded_v1"
    private const val KEY_NOISE_COUNT = "noise_count"
    private const val KEY_ENABLED = "digest_enabled"
    private const val KEY_OTP = "extract_otp"
    private const val KEY_PICKUP = "extract_pickup"
    private const val KEY_PAYMENT = "extract_payment"
    private const val KEY_SCHEDULE = "extract_schedule"
    private const val KEY_IGNORE = "ignore_keywords"

    @Volatile
    private var instance: DigestRepository? = null

    fun getInstance(context: Context): DigestRepository =
      instance ?: synchronized(this) {
        instance ?: DigestRepository(context).also { instance = it }
      }
  }
}
