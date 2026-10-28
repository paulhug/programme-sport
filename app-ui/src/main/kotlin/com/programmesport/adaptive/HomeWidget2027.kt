package com.programmesport.adaptive

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.programmesport.Entry
import com.programmesport.anatomy.Highlight
import com.programmesport.anatomy.HighlightRole
import com.programmesport.anatomy.StructureId
import com.programmesport.experience.chapters.Glance
import com.programmesport.experience.chapters.GlanceSnapshot
import com.programmesport.experience.copilot.SelfWorld
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * C-15 — le Coup d'œil sur l'écran d'accueil du téléphone (CW-UX27-008, P10 §7).
 *
 * Une seule source : [Glance.snapshot], sur un monde construit **sans douleur ni observation Santé** (confidentialité par
 * construction, pas par filtrage d'affichage). Le planning est lu par [plannedFuture], la même lecture que l'écran :
 * aucun second calcul du Coach. Mises à jour : à chaque changement du journal tant qu'un widget existe (séance
 * commencée, série engagée, séance close comprises), et toutes les 30 minutes par une alarme inexacte **non réveillante**
 * (RTC) ; un appareil endormi n'est jamais réveillé pour le widget.
 */
internal object HomeWidgetPrivacy {
    /** Le verrou d'application (préférence locale de [AppLockModel]) : actif, rien de personnel ne sort de l'application. */
    fun appLocked(context: Context): Boolean = runCatching {
        context.applicationContext.getSharedPreferences("device-lock", 0).getBoolean("enabled", false)
    }.getOrDefault(true)
}

internal object GlanceSource {
    /** Le coup d'œil lu dans [entries] (têtes visibles du journal) et le planning réel. */
    suspend fun snapshot(app: SportApplication, entries: List<Entry>, now: Long = System.currentTimeMillis()): GlanceSnapshot {
        val snap = Snapshot(entries, true)
        val sport = runCatching { app.repo.sportSnapshot(app.sessionPack) }.getOrNull()
        val zoneId = snap.settings.timeZoneId ?: ZoneId.systemDefault().id
        val (future, plans) = plannedFuture(app.sessionPack, sport, snap.sessions, now, zoneId)
        val world = SelfWorld(
            activities = snap.activities, sessions = snap.sessions, goals = snap.goals, tests = snap.tests,
            pains = emptyList(), observations = emptyList(), routes = emptyList(),
            pack = app.sessionPack, anatomy = TodayAnatomy.shared.catalog, healthAllowed = false,
            future = future, now = now, zone = ZoneId.of(zoneId), plans = plans,
        )
        return Glance.snapshot(world, snap.live)
    }
}

/** Ce que chaque taille affiche. [snapshot] nul : verrou actif ou journal illisible, rien de personnel n'est montré. */
internal object GlanceWidgetViews {
    private const val FIGURE_W = 360
    private const val FIGURE_H = 300

    fun figure(g: GlanceSnapshot): Bitmap? = runCatching {
        val ops = compileHolo(g.highlights.map { (id, v) ->
            Highlight(StructureId(id), role = if (v >= .6f) HighlightRole.PRIMARY else HighlightRole.SECONDARY, intensity = v.coerceIn(.2f, 1f))
        })
        Bitmap.createBitmap(FIGURE_W, FIGURE_H, Bitmap.Config.ARGB_8888).also { ops.draw(android.graphics.Canvas(it), FIGURE_W.toFloat(), FIGURE_H.toFloat()) }
    }.getOrNull()

    fun open(context: Context, g: GlanceSnapshot?): PendingIntent {
        val live = g?.live != null
        val intent = Intent(context, MainActivity::class.java)
            .setAction(if (live) ActiveSessionNotification.OPEN_SESSION else HomeWidgets.OPEN_TODAY)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(context, if (live) 7041 else 7040, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun large(context: Context) = context.resources.configuration.fontScale >= 1.3f

    fun small(context: Context, g: GlanceSnapshot?, figure: Bitmap?, locked: Boolean): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_glance_small).apply {
            setOnClickPendingIntent(R.id.widget_root, open(context, g))
            if (g == null) { neutral(this, locked, R.id.widget_small_content); return@apply }
            setViewVisibility(R.id.widget_message, View.GONE)
            setViewVisibility(R.id.widget_small_content, View.VISIBLE)
            setTextViewText(R.id.widget_week_count, g.weekCount.toString())
            figure?.let { setImageViewBitmap(R.id.widget_figure, it) }
            setContentDescription(R.id.widget_figure, figureDescription(g))
            setContentDescription(R.id.widget_root, "Programme Sport. ${g.weekFr}. ${figureDescription(g)}. Ouvrir Jour.")
        }

    fun wide(context: Context, g: GlanceSnapshot?, figure: Bitmap?, locked: Boolean): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_glance_wide).apply {
            setOnClickPendingIntent(R.id.widget_root, open(context, g))
            if (g == null) { neutral(this, locked, R.id.widget_wide_content); return@apply }
            setViewVisibility(R.id.widget_message, View.GONE)
            setViewVisibility(R.id.widget_wide_content, View.VISIBLE)
            figure?.let { setImageViewBitmap(R.id.widget_figure, it) }
            setContentDescription(R.id.widget_figure, figureDescription(g))
            val l = g.live
            val n = g.next
            when {
                l != null -> {
                    setTextViewText(R.id.widget_overline, "EN COURS")
                    setTextColor(R.id.widget_overline, EMBER)
                    setTextViewText(R.id.widget_title, l.titleFr)
                    text(this, R.id.widget_detail, l.currentFr)
                    setViewVisibility(R.id.widget_progress, View.VISIBLE)
                    setProgressBar(R.id.widget_progress, l.planned.coerceAtLeast(1), l.done.coerceAtMost(l.planned.coerceAtLeast(1)), false)
                    text(this, R.id.widget_progress_text, l.progressFr)
                }
                n != null -> {
                    setTextViewText(R.id.widget_overline, n.natureFr.uppercase(Locale.FRENCH))
                    setTextColor(R.id.widget_overline, VIOLET)
                    setTextViewText(R.id.widget_title, n.titleFr)
                    text(this, R.id.widget_detail, n.whenFr)
                    setViewVisibility(R.id.widget_progress, View.GONE)
                    text(this, R.id.widget_progress_text, null)
                }
                else -> {
                    setTextViewText(R.id.widget_overline, "RIEN DE PRÉVU")
                    setTextColor(R.id.widget_overline, VIOLET)
                    setTextViewText(R.id.widget_title, "Aucune séance au planning")
                    text(this, R.id.widget_detail, null)
                    setViewVisibility(R.id.widget_progress, View.GONE)
                    text(this, R.id.widget_progress_text, null)
                }
            }
            setTextViewText(R.id.widget_week, g.weekFr)
            // 200 % : le chapitre et la légende de la figure cèdent la place, la séance et la semaine restent entières.
            text(this, R.id.widget_chapter, g.chapterFr.takeUnless { large(context) })
            setViewVisibility(R.id.widget_figure_caption, if (large(context)) View.GONE else View.VISIBLE)
            setContentDescription(R.id.widget_root, "Programme Sport. ${g.descriptionFr} ${g.chapterFr}. ${if (l != null) "Ouvrir la séance." else "Ouvrir Jour."}")
        }

    private fun figureDescription(g: GlanceSnapshot) =
        if (g.body.isEmpty()) "Corps estimé sur 7 jours : aucune série enregistrée"
        else "Sollicitation estimée sur 7 jours : ${g.body.joinToString(", ")}"

    private fun text(v: RemoteViews, id: Int, value: String?) {
        v.setViewVisibility(id, if (value.isNullOrBlank()) View.GONE else View.VISIBLE)
        v.setTextViewText(id, value.orEmpty())
    }

    private fun neutral(v: RemoteViews, locked: Boolean, content: Int) {
        v.setViewVisibility(content, View.GONE)
        v.setViewVisibility(R.id.widget_message, View.VISIBLE)
        val message = if (locked) "Programme Sport est verrouillé. Ouvrir pour voir ta semaine." else "Coup d'œil indisponible pour l'instant. Ouvrir Programme Sport."
        v.setTextViewText(R.id.widget_message, message)
        v.setContentDescription(R.id.widget_root, message)
    }

    private const val EMBER = 0xFFFF6A4A.toInt()
    private const val VIOLET = 0xFFB9A6FF.toInt()
}

internal object HomeWidgets {
    const val OPEN_TODAY = "com.programmesport.OPEN_TODAY"
    const val CADENCE = "com.programmesport.widget.CADENCE"
    private const val CADENCE_MS = 30 * 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val render = Mutex()
    private var observer: Job? = null

    private fun ids(context: Context, type: Class<*>) =
        runCatching { AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, type)) }.getOrNull() ?: IntArray(0)
    fun small(context: Context) = ids(context, GlanceSmallWidget::class.java)
    fun wide(context: Context) = ids(context, GlanceWideWidget::class.java)
    fun any(context: Context) = small(context).isNotEmpty() || wide(context).isNotEmpty()

    /** Au démarrage du processus principal : rien à faire sans widget posé. */
    fun onProcessStart(app: Application) {
        if (Application.getProcessName() != app.packageName) return
        if (any(app)) refresh(app)
    }

    /** Rendu immédiat de tous les widgets, observation du journal et cadence de 30 minutes réarmée. */
    fun refresh(context: Context, pending: BroadcastReceiver.PendingResult? = null): Job? {
        val app = context.applicationContext as? SportApplication
        if (app == null || !any(app)) { pending?.finish(); if (app != null) disarm(app); return null }
        observe(app)
        arm(app)
        return scope.launch {
            try { render(app, null) } finally { pending?.finish() }
        }
    }

    /** Le verrou d'application a changé : widgets et notification se redessinent aussitôt, sans attendre le journal. */
    fun privacyChanged(context: Context) {
        refresh(context)
        (context.applicationContext as? SportApplication)?.activeSession?.privacyChanged()
    }

    suspend fun render(app: SportApplication, entries: List<Entry>?) = render.withLock {
        val small = small(app); val wide = wide(app)
        if (small.isEmpty() && wide.isEmpty()) return@withLock
        val locked = HomeWidgetPrivacy.appLocked(app)
        val g = if (locked) null else runCatching { GlanceSource.snapshot(app, entries ?: app.repo.dashboard.first()) }.getOrNull()
        val figure = g?.let(GlanceWidgetViews::figure)
        val manager = AppWidgetManager.getInstance(app)
        val smallViews = GlanceWidgetViews.small(app, g, figure, locked)
        val wideViews = GlanceWidgetViews.wide(app, g, figure, locked)
        withContext(Dispatchers.Main) {
            small.forEach { manager.updateAppWidget(it, smallViews) }
            wide.forEach { manager.updateAppWidget(it, wideViews) }
        }
        app.activeSession.runtime.diagnostics.count(if (g == null) "widget_rendered_neutral" else "widget_rendered")
    }

    @OptIn(FlowPreview::class)
    @Synchronized private fun observe(app: SportApplication) {
        if (observer?.isActive == true) return
        observer = scope.launch {
            app.repo.dashboard
                .distinctUntilChanged()
                .drop(1)
                .debounce(1_500)
                .collect { entries ->
                    if (!any(app)) { disarm(app); observer?.cancel(); return@collect }
                    render(app, entries)
                }
        }
    }

    private fun cadence(context: Context) = PendingIntent.getBroadcast(context, 7042,
        Intent(context, GlanceSmallWidget::class.java).setAction(CADENCE),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** RTC, pas RTC_WAKEUP : l'alarme attend que l'appareil se réveille de lui-même. */
    fun arm(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.setInexactRepeating(AlarmManager.RTC,
            System.currentTimeMillis() + CADENCE_MS, CADENCE_MS, cadence(context))
    }

    fun disarm(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(cadence(context))
        synchronized(this) { observer?.cancel(); observer = null }
    }
}

/** Les deux tailles partagent le même rendu et la même cadence. */
abstract class GlanceWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == HomeWidgets.CADENCE) { HomeWidgets.refresh(context, goAsync()); return }
        super.onReceive(context, intent)
    }
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) { HomeWidgets.refresh(context, goAsync()) }
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        HomeWidgets.refresh(context, goAsync())
    }
    override fun onEnabled(context: Context) { HomeWidgets.arm(context) }
    override fun onDisabled(context: Context) { if (!HomeWidgets.any(context)) HomeWidgets.disarm(context) }
}

class GlanceSmallWidget : GlanceWidgetProvider()
class GlanceWideWidget : GlanceWidgetProvider()
