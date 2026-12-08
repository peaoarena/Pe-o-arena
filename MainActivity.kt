package com.peaoarena.game

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.RemoteViews
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this)
        setContentView(webView)

        val settings: WebSettings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = true
        settings.mediaPlaybackRequiresUserGesture = false

        webView.webViewClient = WebViewClient()
        webView.webChromeClient = WebChromeClient()

        webView.addJavascriptInterface(AndroidWidgetBridge(this), "AndroidWidgetBridge")

        val launchMode = intent?.getStringExtra("launch_mode") ?: ""
        val url = if (launchMode.isNotEmpty()) {
            "file:///android_asset/www/index.html?mode=$launchMode"
        } else {
            "file:///android_asset/www/index.html"
        }
        webView.loadUrl(url)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        val launchMode = intent?.getStringExtra("launch_mode") ?: return
        if (launchMode.isNotEmpty()) {
            webView.evaluateJavascript("if(window.openModeFromWidget){window.openModeFromWidget('$launchMode');}", null)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }
}

class AndroidWidgetBridge(private val context: Context) {

    @JavascriptInterface
    fun syncWidgetData(jsonStr: String) {
        try {
            val prefs = context.getSharedPreferences("peao_widget_prefs", Context.MODE_PRIVATE)
            prefs.edit().putString("payload", jsonStr).apply()
            WidgetUpdater.updateAll(context)
        } catch (_: Exception) {
        }
    }
}

object WidgetUpdater {
    fun updateAll(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val providers = listOf(
            StreakWidgetProvider::class.java,
            TopStatusWidgetProvider::class.java,
            GardenWidgetProvider::class.java,
            SoccerWidgetProvider::class.java
        )
        for (cls in providers) {
            val ids = mgr.getAppWidgetIds(ComponentName(context, cls))
            if (ids.isNotEmpty()) {
                val intent = Intent(context, cls).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }

    fun getPayload(context: Context): JSONObject {
        val raw = context.getSharedPreferences("peao_widget_prefs", Context.MODE_PRIVATE)
            .getString("payload", null)
        return if (!raw.isNullOrEmpty()) {
            try { JSONObject(raw) } catch (_: Exception) { JSONObject() }
        } else {
            JSONObject()
        }
    }

    fun createLaunchIntent(context: Context, mode: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("launch_mode", mode)
        }
        return PendingIntent.getActivity(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class StreakWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        val data = WidgetUpdater.getPayload(context)
        val days = data.optInt("streakDays", 1)
        val topName = data.optString("topName", "Palmeiras")
        val customColor = data.optString("streakColor", "#FACC15")

        val numberColor = if (days <= 3) {
            Color.WHITE
        } else {
            try { Color.parseColor(customColor) } catch (_: Exception) { Color.parseColor("#FACC15") }
        }

        for (id in ids) {
            val views = RemoteViews(context.packageName, R.layout.widget_peao_card)
            views.setTextViewText(R.id.widget_badge, "🔥 OFENSIVA DIÁRIA")
            views.setTextViewText(R.id.widget_big_value, "$days ${if (days == 1) "DIA" else "DIAS"}")
            views.setTextColor(R.id.widget_big_value, numberColor)
            views.setTextViewText(R.id.widget_subtitle, "🌀 $topName")
            views.setOnClickPendingIntent(R.id.widget_root, WidgetUpdater.createLaunchIntent(context, "lobby", 101))
            mgr.updateAppWidget(id, views)
        }
    }
}

class TopStatusWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        val data = WidgetUpdater.getPayload(context)
        val topName = data.optString("topName", "Palmeiras")
        val petName = data.optString("petName", "Gato UIA")
        val wins = data.optInt("totalWins", 0)

        for (id in ids) {
            val views = RemoteViews(context.packageName, R.layout.widget_peao_card)
            views.setTextViewText(R.id.widget_badge, "🌀 MEU PEÃO")
            views.setTextViewText(R.id.widget_big_value, topName)
            views.setTextColor(R.id.widget_big_value, Color.parseColor("#38BDF8"))
            views.setTextViewText(R.id.widget_subtitle, "🐾 $petName • 🏆 $wins vitórias")
            views.setOnClickPendingIntent(R.id.widget_root, WidgetUpdater.createLaunchIntent(context, "battle", 102))
            mgr.updateAppWidget(id, views)
        }
    }
}

class GardenWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        val data = WidgetUpdater.getPayload(context)
        val coins = data.optString("coins", "5.000")
        val ready = data.optString("readyPlants", "0")

        for (id in ids) {
            val views = RemoteViews(context.packageName, R.layout.widget_peao_card)
            views.setTextViewText(R.id.widget_badge, "🌱 JARDIM & MOEDAS")
            views.setTextViewText(R.id.widget_big_value, "🪙 $coins")
            views.setTextColor(R.id.widget_big_value, Color.parseColor("#4ADE80"))
            views.setTextViewText(R.id.widget_subtitle, "🌾 $ready prontas para colher")
            views.setOnClickPendingIntent(R.id.widget_root, WidgetUpdater.createLaunchIntent(context, "plants", 103))
            mgr.updateAppWidget(id, views)
        }
    }
}

class SoccerWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        val data = WidgetUpdater.getPayload(context)
        val goals = data.optInt("soccerGoals", 0)
        val arenaStyle = if (data.optString("soccerSurface", "quadra") == "campo") "Campo" else "Quadra"

        for (id in ids) {
            val views = RemoteViews(context.packageName, R.layout.widget_peao_card)
            views.setTextViewText(R.id.widget_badge, "⚽ FUTEBOL DE PEÃO")
            views.setTextViewText(R.id.widget_big_value, "$goals GOLS")
            views.setTextColor(R.id.widget_big_value, Color.parseColor("#FBBF24"))
            views.setTextViewText(R.id.widget_subtitle, "🏟️ Jogar na $arenaStyle")
            views.setOnClickPendingIntent(R.id.widget_root, WidgetUpdater.createLaunchIntent(context, "soccer", 104))
            mgr.updateAppWidget(id, views)
        }
    }
}
