package com.programmesport.adaptive

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.security.NetworkSecurityPolicy
import androidx.health.connect.client.HealthConnectClient
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Only this app and public OS version metadata. No journal, identifiers or health tokens. */
data class AppDiagnostics(val rows: List<Pair<String, String>>) {
    fun report(): String = buildString {
        appendLine("Programme Sport — diagnostic local")
        rows.forEach { (label, value) -> appendLine("$label : $value") }
        append(
            "Play Protect : résultat non accessible à ce diagnostic. Joindre le texte de l’alerte."
        )
    }
}

internal fun boundedSha256(input: InputStream, maximumBytes: Long): String {
    require(maximumBytes > 0)
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(65536)
    var total = 0L
    while (true) {
        val count = input.read(buffer)
        if (count == -1) break
        total += count
        require(total <= maximumBytes) { "Fichier trop volumineux pour ce diagnostic" }
        digest.update(buffer, 0, count)
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

internal fun appDiagnostics(context: Context): AppDiagnostics {
    val unknown = "Indisponible"
    val info = runCatching {
        context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
        )
    }
        .getOrNull()
    val application = context.applicationInfo
    val signatures =
        info
            ?.signingInfo
            ?.apkContentsSigners
            .orEmpty()
            .map {
                it.toByteArray().inputStream().use { input -> boundedSha256(input, 1024 * 1024) }
            }
            .sorted()
    val apkHash = runCatching {
        File(application.sourceDir).inputStream().use { boundedSha256(it, 128L * 1024 * 1024) }
    }
        .getOrNull()
    val cleartext = runCatching {
        NetworkSecurityPolicy.getInstance().isCleartextTrafficPermitted
    }
        .getOrNull()
    val health = runCatching {HealthConnectClient.getSdkStatus(context)}.getOrNull()
    val pack = runCatching {com.programmesport.ContentPack.evidence()}.getOrNull()
    return AppDiagnostics(
        listOf(
            "Application" to context.packageName,
            "Version installée" to (info?.versionName ?: unknown),
            "Code de version" to (info?.longVersionCode?.toString() ?: unknown),
            "Révision source" to BuildConfig.SOURCE_REVISION,
            "Construction de recette" to BuildConfig.RECIPE_RUN,
            "Modèle appareil" to "${Build.MANUFACTURER} ${Build.MODEL}",
            "Schéma journal attendu" to com.programmesport.Versions.DB.toString(),
            "MapView (processus local)" to "créations=${NativeMapDiagnostics.created.get()} ; destructions=${NativeMapDiagnostics.destroyed.get()}",
            "Transport tuiles natif (processus local, hors cache interne)" to NativeTileDiagnostics.summary(),
            "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "Correctif de sécurité Android" to Build.VERSION.SECURITY_PATCH.ifBlank { unknown },
            "Mode débogable" to
                if (application.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) "Oui" else "Non",
            "Trafic réseau non chiffré" to
                when (cleartext) {
                    true -> "Autorisé"
                    false -> "Interdit"
                    null -> unknown
                },
            "Certificat de signature SHA-256" to signatures.joinToString(" ; ").ifBlank { unknown },
            "APK de base SHA-256" to (apkHash ?: unknown),
            "APK complémentaires" to application.splitSourceDirs.orEmpty().size.toString(),
            "Health Connect sur cet appareil" to when(health) {
                HealthConnectClient.SDK_AVAILABLE -> "Disponible"
                HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> "Mise à jour du fournisseur requise"
                else -> "Indisponible"
            },
            "Samsung Health direct" to if (BuildConfig.SAMSUNG_HEALTH_SDK)
                "SDK 1.1.0 intégré — permissions et lecture à vérifier dans Samsung Health direct"
            else "SDK absent de cet APK — aucune connexion directe simulée",
            "Strava" to "Non configuré — aucun OAuth simulé",
            "Pack de contenu actif" to (pack?.let {"${it.id} ${it.version} · empreinte ${if(it.valid) "valide" else "invalide"}"} ?: unknown),
            "Pack distant" to "Non configuré — repli sur le pack local vérifié",
            "Runtime séance (local)" to (context.applicationContext as? SportApplication)?.activeSession?.runtime?.let { runtime ->
                (runtime.diagnostics.snapshot() + runtime.resourceCounts().mapValues { it.value.toString() }).toSortedMap()
                    .entries.joinToString(" ; ") { "${it.key}=${it.value}" }
            }.orEmpty(),
        )
    )
}

@Composable
fun DiagnosticsScreen(dismiss: () -> Unit) {
    val context = LocalContext.current
    var details by remember { mutableStateOf<AppDiagnostics?>(null) }
    var error by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    var copyError by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val result = withContext(Dispatchers.IO) { runCatching { appDiagnostics(context) } }
        details = result.getOrNull()
        error = result.isFailure
    }
    DiagnosticsContent(details, error, copied, copyError, dismiss) { report ->
        copyError =
            runCatching {
                context
                    .getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("Diagnostic Programme Sport", report))
            }
                .isFailure
        copied = !copyError
    }
}

@Composable
internal fun DiagnosticsContent(
    details: AppDiagnostics?,
    error: Boolean,
    copied: Boolean,
    copyError: Boolean,
    dismiss: () -> Unit,
    copy: (String) -> Unit,
) {
    var technical by rememberSaveable {mutableStateOf(false)}
    var protectHelp by rememberSaveable {mutableStateOf(false)}
    FormDialog("Informations de diagnostic", dismiss) {
        SignatureSurface(SignatureTone.CALM) {
            Text("Ton installation",style=MaterialTheme.typography.headlineSmall)
            Text("Les repères de cette version et des services disponibles sur ce téléphone.",style=MaterialTheme.typography.bodyMedium)
            details?.rows?.filter {it.first in setOf("Version installée","Android","Health Connect sur cet appareil","Samsung Health direct","Pack de contenu actif")}?.forEach { (label,value)->
                Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text(label,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if(label=="Android")value.substringBefore(" (API") else value,style=MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Text("Ces informations ne contiennent ni données de santé, ni emplacement, ni identifiant personnel.",style=MaterialTheme.typography.bodyMedium)
        Text(
            "Rien n’est envoyé automatiquement. Copier place uniquement le texte affiché dans ton presse-papiers."
        )
        Text(
            "Ce panneau ne fournit pas le verdict de Play Protect. En cas d’alerte, garde son texte exact et laisse la protection activée."
        )
        TextButton({protectHelp=!protectHelp},Modifier.testTag("diagnostics-play-protect-help")) {
            Text(if(protectHelp)"Masquer l’aide Play Protect" else "Aide en cas d’alerte Play Protect")
        }
        if(protectHelp)Text("Si Play Protect affiche « Analyse impossible à terminer », aucun verdict ne peut être déduit de ce message. Réessaie plus tard ou sur un autre réseau, en conservant la protection active. En cas de problème persistant, garde le texte exact de l’alerte avec le rapport ci-dessous.",style=MaterialTheme.typography.bodySmall)
        if (details == null)
            Text(
                if (error) "Diagnostic indisponible. Tu peux fermer cet écran et réessayer."
                else "Lecture des informations de cette application…"
            )
        details?.let {
            TextButton({technical=!technical},Modifier.testTag("diagnostics-expand")) {
                Text(if(technical)"Masquer le rapport technique" else "Voir le rapport technique")
            }
            if(technical) {
                val mapState by MapLoadCenter.state.collectAsState()
                val mapOnline by rememberMapBackgroundPreference()
                MapFundInformation(mapState.observations.lastOrNull()?.provider?.label ?: "Aucun fournisseur observé", mapOnline, mapState)
                Surface(shape=RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.surface) {
                    SelectionContainer {Text(it.report(),Modifier.padding(16.dp).testTag("diagnostics-report"),style=MaterialTheme.typography.bodySmall)}
                }
                Button({ copy(it.report()) }, Modifier.fillMaxWidth().testTag("diagnostics-copy")) {
                    Text("Copier le diagnostic")
                }
            }
        }
        if (copied) Text("Diagnostic copié. Tu choisis à qui le transmettre.")
        if (copyError)
            Text(
                "Copie impossible. Tu peux sélectionner le texte ou faire une capture de cet écran."
            )
    }
}
