package com.programmesport.adaptive

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.AbsoluteSizeSpan
import android.text.style.StyleSpan
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.programmesport.experience.chapters.Chapter
import com.programmesport.experience.chapters.Chapters
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * C-17 — un chapitre partagé en image (CW-UX27-008, P10 §7).
 *
 * L'image porte **exactement** [Chapters.shareFr] : le titre, le récit sans le corps, au plus quatre moments et la
 * signature. Rien d'autre n'y est dessiné (ni corps, ni douleur, ni santé, ni note). Elle est rendue hors écran à taille
 * fixe (1080 × 1350, 4:5), indépendamment du thème et de la taille de texte de l'appareil, et l'aperçu montre ce même
 * bitmap. Le fichier vit dans un sous-dossier du cache, seul chemin déclaré au [FileProvider] ; la cible choisie reçoit
 * une lecture temporaire de ce seul URI. Annulé : effacé aussitôt. Partagé : effacé après [KEEP_MS] ou au partage suivant,
 * et au démarrage de l'application. Jamais enregistré dans la galerie.
 */
internal object ChapterShareImage {
    const val WIDTH = 1080
    const val HEIGHT = 1350
    const val DIR = "partage-chapitres"
    const val EXTRA_FILE = "com.programmesport.share.FILE"
    /** Le temps laissé à l'application choisie pour lire l'image. */
    const val KEEP_MS = 10 * 60_000L
    /** Le choix d'une cible peut arriver juste après le retour du sélecteur. */
    private const val CHOICE_GRACE_MS = 3_000L
    private const val PAD = 88f
    private val chosen = ConcurrentHashMap.newKeySet<String>()
    /** Les seules images partageables : un chapitre (C-17) ou une période du Corps numérique (P7, estimation). */
    val PREFIXES = setOf("chapitre", "corps")
    val NAME = Regex("(chapitre|corps)-[0-9a-f-]{36}\\.png")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun text(c: Chapter): String = Chapters.shareFr(c)

    fun render(context: Context, c: Chapter): Bitmap {
        val text = text(c)
        val palette = Universes.palette(Universe.TODAY, true)
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = WIDTH.toFloat(); val h = HEIGHT.toFloat()
        canvas.drawRect(0f, 0f, w, h, Paint().apply {
            shader = LinearGradient(0f, 0f, w, h, palette.hero.map { it.toArgb() }.toIntArray(), null, Shader.TileMode.CLAMP)
        })
        val r = maxOf(w, h) * .75f
        canvas.drawCircle(w * .92f, 0f, r, Paint().apply {
            shader = RadialGradient(w * .92f, 0f, r, intArrayOf(0x33FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP)
        })
        val layout = fit(context, text, palette.onHero.toArgb())
        canvas.save()
        canvas.translate(PAD, ((h - layout.height) / 2f).coerceAtLeast(PAD))
        layout.draw(canvas)
        canvas.restore()
        return bitmap
    }

    /** La plus grande taille où tout le texte tient : aucune ligne n'est coupée ni cachée. */
    private fun fit(context: Context, text: String, color: Int, maxHeight: Float = HEIGHT - 2 * PAD): StaticLayout {
        val width = (WIDTH - 2 * PAD).toInt()
        val body = runCatching { context.resources.getFont(R.font.space_grotesk_500) }.getOrDefault(Typeface.SANS_SERIF)
        var size = 52f
        while (true) {
            val titleEnd = text.indexOf('\n').takeIf { it > 0 } ?: text.length
            val styled = SpannableString(text).apply {
                setSpan(StyleSpan(Typeface.BOLD), 0, titleEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(AbsoluteSizeSpan((size * 1.45f).toInt()), 0, titleEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; textSize = size; typeface = body }
            val layout = StaticLayout.Builder.obtain(styled, 0, styled.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.18f).setIncludePad(false).build()
            if (layout.height <= maxHeight || size <= 20f) return layout
            size -= 2f
        }
    }

    /**
     * L'image d'une période du Corps numérique : la figure **hachurée** (estimation), puis [text] (voir
     * `BodyVoyage.shareFr`). Fond de l'instrument (`0C0810`), toujours sombre ; aucune donnée de santé ni douleur.
     */
    fun renderBody(context: Context, figure: NativeDrawOps, text: String): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xFF0C0810.toInt())
        val top = PAD; val figH = HEIGHT * .52f
        canvas.save(); canvas.translate(PAD, top)
        figure.draw(canvas, WIDTH - 2 * PAD, figH)
        canvas.restore()
        val hatch = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x0DFFFFFF; strokeWidth = 2.4f }
        var x = -figH
        while (x < WIDTH) { canvas.drawLine(x, top + figH, x + figH, top, hatch); x += 22f }
        val layout = fit(context, text, 0xFFFFFFFF.toInt(), HEIGHT - figH - 3 * PAD)
        canvas.save(); canvas.translate(PAD, top + figH + PAD); layout.draw(canvas); canvas.restore()
        return bitmap
    }

    private fun dir(context: Context) = File(context.cacheDir, DIR)

    /** Écrit l'image dans le cache privé ; renvoie le nom de fichier (aléatoire, sans titre ni date). */
    fun prepare(context: Context, image: Bitmap, prefix: String = "chapitre"): String {
        require(prefix in PREFIXES)
        purge(context, KEEP_MS)
        val dir = dir(context).apply { mkdirs() }
        val name = "$prefix-${UUID.randomUUID()}.png"
        File(dir, name).outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return name
    }

    fun uri(context: Context, name: String): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.partage", File(dir(context), name))

    fun chooser(context: Context, name: String, titleFr: String): Intent {
        val uri = uri(context, name)
        val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(titleFr, uri)
        val choice = PendingIntent.getBroadcast(context, name.hashCode(),
            Intent(context, ChapterShareChosenReceiver::class.java).putExtra(EXTRA_FILE, name),
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Intent.createChooser(send, titleFr, choice.intentSender).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    fun markChosen(name: String) { chosen += name }

    /** Retour du sélecteur : sans cible choisie, l'image est effacée ; choisie, elle l'est après [KEEP_MS]. */
    fun finished(context: Context, name: String) {
        val app = context.applicationContext
        scope.launch {
            delay(CHOICE_GRACE_MS)
            if (!chosen.remove(name)) { delete(app, name); return@launch }
            delay(KEEP_MS)
            delete(app, name)
        }
    }

    fun delete(context: Context, name: String) {
        runCatching { context.revokeUriPermission(uri(context, name), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        File(dir(context), name).delete()
    }

    /** Efface les images plus anciennes que [olderThanMs] (0 : toutes). */
    fun purge(context: Context, olderThanMs: Long = KEEP_MS) {
        val limit = System.currentTimeMillis() - olderThanMs
        dir(context).listFiles()?.filter { it.isFile && it.lastModified() <= limit }?.forEach { delete(context, it.name) }
    }
}

/** Reçoit du sélecteur Android le seul fait qu'une cible a été choisie (jamais laquelle n'est conservée). */
class ChapterShareChosenReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        intent.getStringExtra(ChapterShareImage.EXTRA_FILE)?.takeIf { it.matches(ChapterShareImage.NAME) }
            ?.let(ChapterShareImage::markChosen)
    }
}
