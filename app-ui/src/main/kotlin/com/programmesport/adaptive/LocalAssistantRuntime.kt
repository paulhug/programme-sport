package com.programmesport.adaptive

import android.content.Context
import android.net.Uri
import com.programmesport.AssistantFallbackReason
import com.programmesport.InferenceBudget
import com.programmesport.InferenceBudgets
import com.programmesport.InferenceMemoryPolicy
import com.programmesport.LocalInferenceUnavailable
import com.programmesport.ChatConversation
import com.programmesport.ChatReply
import com.programmesport.LocalChatBackend
import com.programmesport.LocalModelCard
import com.programmesport.LocalModels
import com.programmesport.MemoryVerdict
import com.programmesport.ModelTrust
import com.programmesport.RawInferenceMetrics
import com.programmesport.RemoteModelFile
import com.programmesport.RemoteModelListing
import com.programmesport.SystemMemorySnapshot
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.currentCoroutineContext
import com.programmesport.ScreenFailures
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.coroutineContext

/**
 * Le fournisseur de modèle local : installer, vérifier, exécuter — pour **le modèle choisi**,
 * quel qu'il soit.
 *
 * ## Ce que ce cycle change
 *
 * Jusqu'à la 0.38, ce fichier ne connaissait qu'un modèle. L'extension `.litertlm`, l'hôte de
 * téléchargement, la taille et l'empreinte étaient écrits en dur, et le choix se faisait par
 * `candidates.first()`. « Changer de modèle » n'était donc pas un réglage : c'était une
 * réécriture, et c'est une des raisons pour lesquelles Gemma E4B a occupé plus d'une dizaine de
 * bêtas sans jamais être mis en concurrence.
 *
 * Tout cela vient désormais de la carte du modèle ([LocalModelCard], catalogue
 * [com.programmesport.LocalModels]). Ajouter un candidat est un ajout de donnée. Aucune couche
 * au-dessus — conversation, moteur sportif, persistance, actions, interface — ne sait lequel
 * est installé : elles voient un [LocalLanguageBackend], et rien d'autre.
 *
 * ## Deux façons d'installer, et ce que chacune permet d'affirmer
 *
 * [ModelTrust.PINNED] : l'empreinte est dans le code, l'installation la vérifie, un écart
 * refuse le fichier. Inchangé.
 *
 * [ModelTrust.OBSERVED_AT_INSTALL] : l'empreinte n'est pas connue d'avance — elle n'est
 * calculable nulle part depuis l'environnement de développement, `huggingface.co` y étant hors
 * politique d'égress. Le fichier est alors téléchargé **depuis le dépôt et la révision
 * épinglés**, son empreinte est calculée, et **rien n'est activé tant que vous ne l'avez pas
 * confirmée** en la comparant à celle publiée par le dépôt. Une fois confirmée elle est
 * épinglée localement et revérifiée à chaque démarrage, exactement comme l'autre.
 *
 * La nuance est écrite partout où elle compte : l'application ne prétend pas avoir vérifié une
 * provenance qu'elle a seulement constatée. C'est ce qui distingue une provenance d'une
 * provenance fabriquée — et c'est ce qui permet enfin de comparer deux modèles au lieu d'en
 * défendre un seul.
 */
internal class LocalAssistantRuntime(private val context: Context) : LocalChatBackend {
    private val mutex = Mutex()
    val downloadBytes = MutableStateFlow(0L)
    val downloadStage = MutableStateFlow("idle")

    /**
     * Pourquoi la dernière installation ne s'est pas faite, en une phrase lisible, ou `null`.
     *
     * Avant ce cycle, **toutes** les façons d'échouer ici rendaient le même écran : un 404, une
     * coupure réseau, un disque plein, un serveur qui refuse la reprise et une empreinte fausse
     * produisaient tous « Modèle non installé : vérifiez le fichier et l'espace libre. » Or
     * c'est l'écran que la recette physique a vu dix bêtas de suite, et il ne désignait rien.
     * Un message qui couvre tout ne dit rien.
     */
    val installError = MutableStateFlow<String?>(null)

    /** Empreinte constatée, en attente de votre confirmation. Null le reste du temps. */
    val pendingDigest = MutableStateFlow<String?>(null)

    /**
     * L'installation appartient à l'application, pas à un écran.
     *
     * C'est la correction de fond de ce cycle, et elle explique le symptôme physique. Le
     * téléchargement vivait dans le `rememberCoroutineScope()` de la carte « Modèle local »,
     * elle-même à l'intérieur d'un panneau repliable de l'écran Assistant. Replier le panneau,
     * ouvrir une autre page, revenir en arrière : la composition est oubliée, sa portée est
     * annulée, et **3,66 Go en cours de route s'arrêtent sans un mot**. Il fallait donc
     * regarder une barre de progression pendant vingt minutes sans rien toucher pour que
     * l'installation aboutisse — et « modèle non installé » était la conséquence exacte de ne
     * pas l'avoir fait.
     *
     * La portée vit désormais ici, dans un objet dont la durée de vie est celle du processus.
     * Quitter l'écran ne fait plus rien ; revenir retrouve la progression en cours.
     */
    private val installScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var installJob: Job? = null
    private val installGeneration = java.util.concurrent.atomic.AtomicLong()
    private val installOwner=LocalModelInstallOwner(installGeneration::get,{card.id},this)
    private val transferConnection = java.util.concurrent.atomic.AtomicReference<HttpURLConnection?>()

    /** Le fichier réellement proposé par le dépôt, une fois constaté sur l'appareil. */
    private var resolved: RemoteModelFile? = null

    /**
     * Le modèle choisi, **observable**.
     *
     * Jusqu'à la 0.40 incluse, `card` relisait le fichier de sélection à chaque accès et rien ne
     * signalait son changement. L'écran tenait donc sa propre variable `chosenId` à côté, et deux
     * sources de vérité décrivaient une seule décision. Dès que la sélection changeait ailleurs
     * — la bannière « essayer ce modèle » appelle aussi [select] — le point « ● » marquait une
     * ligne et le bouton installait l'autre. C'est le défaut rapporté sur l'appareil : « la
     * sélection ne correspond pas au bouton d'installation ».
     *
     * Une seule source, observable, supprime la classe entière de ce défaut : l'écran ne peut
     * plus afficher autre chose que ce qui sera installé.
     */
    private val _selected = MutableStateFlow(assistantSelectedCard(context))
    val selected: StateFlow<LocalModelCard> = _selected

    val card: LocalModelCard get() = _selected.value

    override val modelId get() = card.id

    private val directory get() = assistantModelDirectory(context)

    // The native engine itself never runs in this (UI) process: see NativeInferenceEngine
    // and InferenceService. A native OOM or crash can then only take down the isolated
    // ":inference" process, never the application the user is looking at.
    val activeBackend = MutableStateFlow("")
    val backendNote = MutableStateFlow("")
    private val evidenceGate=Any()
    val runtimeEvidence = MutableStateFlow(AssistantRuntimeEvidence(card.id))
    private val engineGeneration = java.util.concurrent.atomic.AtomicLong()
    private val remoteClient by lazy { RemoteInferenceClient(context) { reason ->
        synchronized(evidenceGate) {
            engineGeneration.incrementAndGet()
            runtimeEvidence.update { it.unloaded(reason) }
            activeBackend.value = ""
        }
    } }

    private fun refreshEvidence() = synchronized(evidenceGate) {
        val model=card;val token=assistantFileToken(context,model)
        val old=runtimeEvidence.value
        val same=old.modelId==model.id && old.fileToken==token
        if(!same) {engineGeneration.incrementAndGet();activeBackend.value=""}
        runtimeEvidence.value=(if(same)old else AssistantRuntimeEvidence(model.id,token)).copy(
            filePresent=assistantModelFile(context,model)?.isFile == true,installationVerified=assistantReceiptCurrent(context,model) &&
                !(same && old.failure==AssistantFallbackReason.MODEL_FILE_ALTERED))
    }

    private fun recordFailure(generation:Long,reason:AssistantFallbackReason)=synchronized(evidenceGate) {
        refreshEvidence()
        if(engineGeneration.get()==generation) {
            runtimeEvidence.update {it.unloaded(reason)}
            activeBackend.value=""
        }
    }

    private fun recordSuccess(generation:Long,backend:String,note:String,answered:Boolean)=synchronized(evidenceGate) {
        refreshEvidence()
        if(engineGeneration.get()==generation && backend.isNotBlank() && runtimeEvidence.value.filePresent) {
            activeBackend.value=backend
            if(note.isNotBlank())backendNote.value=note
            runtimeEvidence.update {if(answered)it.answered() else it.loaded()}
            true
        } else false
    }

    init {
        refreshStage()
    }

    /**
     * Plafond absolu d'un téléchargement dont la taille n'est pas épinglée. Il ne remplace pas
     * la vérification d'empreinte : il borne seulement ce qu'un serveur peut faire écrire sur
     * le disque avant qu'une empreinte puisse être calculée.
     */
    private val unpinnedCeilingBytes = 8L * 1024 * 1024 * 1024

    private val headroomBytes = 256L * 1024 * 1024

    /**
     * Relit l'état réel du disque.
     *
     * La reprise fait partie de cet état : un `.part` de deux gigaoctets laissé par une session
     * précédente était invisible au redémarrage — `downloadBytes` repartait à zéro, le bouton
     * annonçait « Démarrer le téléchargement », et la personne n'avait aucune raison de croire
     * qu'elle ne repartait pas de zéro. La reprise fonctionnait pourtant (en-tête `Range`) ;
     * c'est seulement l'écran qui ne la disait pas. Un travail déjà fait qu'on n'annonce pas
     * est un travail que l'utilisateur refait.
     */
    fun refreshStage() {
        // La sélection fait partie de l'état réel du disque : un effacement des données de
        // l'application la remet au défaut, et l'écran doit le voir.
        _selected.value = assistantSelectedCard(context)
        val current = card
        refreshEvidence()
        pendingDigest.value = readPending(current)
        val partial = partialFile(current).length()
        downloadStage.value = when {
            assistantModelInstalled(context, current) -> "installed"
            pendingDigest.value != null -> "awaiting-confirmation"
            installJob?.isActive == true -> downloadStage.value
            partial > 0 -> "paused"
            else -> "idle"
        }
        if (downloadStage.value !in setOf("downloading", "verifying", "resolving")) {
            downloadBytes.value = if (downloadStage.value == "paused") partial else 0L
        }
    }

    /** Choisit un modèle et remet à zéro tout ce qui décrivait le précédent. */
    fun select(chosen: LocalModelCard) {
        pauseInstall()
        // Le fichier d'abord : il est la mémoire partagée avec le processus d'inférence. L'état
        // observable ensuite, et seulement si l'écriture a réussi — sans quoi l'écran annoncerait
        // un choix que le moteur ne verrait pas.
        assistantSelectCard(context, chosen)
        _selected.value = chosen
        resolved = null
        installError.value = null
        releaseEngine()
        refreshStage()
    }

    /**
     * Installe le modèle choisi. Idempotent : rappeler pendant qu'une installation tourne ne
     * lance pas une seconde copie, ce qui écrirait deux fois dans le même `.part`.
     */
    fun startInstall() {
        startTransfer { model -> downloadModel(model) }
    }

    /** The selected document, like a download, belongs to the application process. */
    fun startImport(uri: Uri) {
        startTransfer { model -> importModel(uri, model) }
    }

    @Synchronized private fun startTransfer(transfer: suspend (LocalModelCard) -> Unit) {
        if (installJob?.isActive == true) return
        val model = card
        val ticket = installGeneration.incrementAndGet()
        installError.value = null
        installJob = installScope.launch(start = CoroutineStart.LAZY) {
            try {
                transfer(model)
            } catch (cancelled: CancellationException) {
                synchronized(this@LocalAssistantRuntime) {
                    if (installGeneration.get() == ticket) downloadStage.value = "paused"
                }
                throw cancelled
            } catch (failure: Throwable) {
                // `Throwable` pour attraper aussi les `Error` d'un fournisseur absent, mais
                // jamais une erreur de machine virtuelle : après une `OutOfMemoryError`,
                // prétendre que l'installation continue fausserait le diagnostic mémoire dont
                // l'IA locale a précisément besoin. Même règle que ScreenAction.
                if (com.programmesport.ScreenFailures.fatal(failure)) throw failure
                synchronized(this@LocalAssistantRuntime) {if (installGeneration.get() == ticket) {
                    downloadStage.value = "error"
                    installError.value = installFailureMessage(failure)
                }}
            } finally {
                synchronized(this@LocalAssistantRuntime) {
                    if (installGeneration.get() == ticket) refreshStage()
                }
            }
        }.also { it.start() }
    }

    /** Suspend l'installation. Le `.part` reste : reprendre ne recommence pas de zéro. */
    @Synchronized fun pauseInstall() {
        installGeneration.incrementAndGet()
        val running = installJob
        // L'état se lit AVANT l'annulation : après `cancel`, `isActive` est faux et la
        // condition ne dirait plus rien de ce qui se passait.
        val wasRunning = running?.isActive == true
        installJob = null
        running?.cancel()
        transferConnection.getAndSet(null)?.let { connection -> installScope.launch { connection.disconnect() } }
        downloadStage.value=when {
            assistantModelInstalled(context,card)->"installed"
            readPending(card)!=null->"awaiting-confirmation"
            wasRunning || downloadBytes.value>0L->"paused"
            else->downloadStage.value
        }
    }

    /** Public text is limited to exact authored refusals and bounded numeric facts. */
    private object InstallFailurePresentation {
        private const val fallback="L'installation n'a pas abouti. Reprends le téléchargement."
        private val businessMessages=setOf(
            "Le modèle sélectionné a changé. Relance son installation.",
            "Empreinte du modèle incorrecte : installation refusée.",
            "Ce fichier ne correspond pas au modèle attendu.",
            "Ce modèle n'a aucune adresse de téléchargement : rien à installer.",
            "Le téléchargement en cours dépasse la taille attendue. Efface-le et recommence.",
            "Le dépôt renvoie en boucle : téléchargement abandonné.",
            "Le dépôt annonce une redirection sans destination.",
            "Le dépôt ne reprend pas ce téléchargement où il s'était arrêté. Efface-le et recommence.",
            "Le fichier reçu dépasse la taille attendue : téléchargement interrompu.",
            "Le téléchargement est incomplet. Reprends pour recevoir les octets manquants.",
            "Le fichier reçu ne fait pas la taille attendue : installation refusée.",
            "Le dépôt n'a envoyé aucun octet.",
            "Ce modèle n'est pas installable dans cette version.",
            "Empreinte du modèle incorrecte : le fichier existant est conservé. Reprenez l'installation.",
            "Le fichier reçu ne correspond pas à l'empreinte publiée par le dépôt : installation refusée. Le téléchargement a probablement été altéré en chemin. Reprends-le.",
        ) + LocalModels.all.flatMap { model -> listOf(
            "Espace libre insuffisant pour installer « " + model.title + " ».",
            "« " + model.title + " » n'est pas installable dans cette version : " + model.blocker,
        ) }
        private val missingSpace=Regex("""Espace libre insuffisant : il manque environ ([0-9]{1,13}) Mo\.""")
        private val httpStatus=Regex("""Le dépôt a répondu HTTP ([1-5][0-9]{2})\. Reprends plus tard\.""")
        private val licence=Regex("""Le dépôt refuse l'accès à ce fichier \(HTTP (401|403)\)\. Ce modèle demande peut-être une acceptation de licence sur [^\r\n]+\.""")
        private val missingFile=Regex("""Le dépôt ne contient aucun fichier « [^\r\n]+ » \(HTTP 404\)\. Choisis un autre modèle\.""")
        private val redirectHost=Regex("""Le dépôt renvoie vers un hôte que l'application n'autorise pas \([^\r\n()]{1,253}\)\.""")

        fun message(failure:Throwable):String {
            // A platform exception never becomes authored prose merely by containing spaces.
            when(failure) {
                is java.net.UnknownHostException -> return "Dépôt injoignable : vérifie ta connexion, puis reprends le téléchargement."
                is java.net.SocketTimeoutException -> return "La connexion est trop lente ou s'est interrompue. Reprends : le téléchargement repart où il s'est arrêté."
                is java.io.IOException -> return "Le téléchargement s'est interrompu. Reprends : il repart où il s'est arrêté."
            }
            if(failure !is IllegalArgumentException && failure !is IllegalStateException)return fallback
            val value=failure.message?.takeIf {it.length<=300} ?: return fallback
            if(value in businessMessages)return value
            missingSpace.matchEntire(value)?.let {return "Espace libre insuffisant : il manque environ " + it.groupValues[1] + " Mo."}
            httpStatus.matchEntire(value)?.let {return "Le dépôt a répondu HTTP " + it.groupValues[1] + ". Reprends plus tard."}
            licence.matchEntire(value)?.let {return "Le dépôt refuse l'accès à ce fichier (HTTP " + it.groupValues[1] + "). Ce modèle demande peut-être une acceptation de licence."}
            if(missingFile.matches(value))return "Le dépôt ne contient pas le fichier attendu (HTTP 404). Choisis un autre modèle."
            if(redirectHost.matches(value))return "Le dépôt renvoie vers un hôte que l'application n'autorise pas."
            return fallback
        }
    }

    /**
     * Les diagnostics de plateforme restent privés. Les refus métier connus conservent leur
     * action ; un hôte ou un nom de fichier reçu n'entre jamais dans la phrase publique.
     */
    private fun installFailureMessage(failure: Throwable): String = InstallFailurePresentation.message(failure)

    fun installed(): Boolean = assistantModelInstalled(context, card)

    /** A damaged activated payload is present, even when it cannot be loaded. */
    fun filePresent(): Boolean = assistantModelFile(context, card)?.isFile == true

    /**
     * Ce candidat-là est-il installé ?
     *
     * Le sélecteur en a besoin, et son absence était un piège. La 0.39 a ouvert le choix entre
     * plusieurs modèles sans jamais dire lesquels étaient sur l'appareil : choisir une autre
     * entrée faisait basculer l'Assistant en repli déterministe **immédiatement et en
     * silence**, alors que le modèle précédent, lui, était toujours là. Rien à l'écran ne
     * permettait de comprendre ce qui venait de se passer, ni de revenir.
     */
    fun installed(candidate: LocalModelCard): Boolean = assistantModelInstalled(context, candidate)

    /** Les octets déjà reçus pour ce candidat — un téléchargement suspendu reste visible. */
    fun partialBytes(candidate: LocalModelCard): Long = partialFile(candidate).length()

    fun availableBytes(): Long = directory.usableSpace

    /**
     * La taille attendue : celle du reçu si le modèle est installé, celle que le dépôt a
     * réellement annoncée si elle a été constatée, l'annonce du catalogue sinon. Jamais
     * inventée, et dans cet ordre — du plus constaté au plus supposé.
     */
    fun requiredBytes(): Long =
        assistantExpectedBytes(context, card)
            ?: resolved?.sizeBytes?.takeIf { it > 0 }
            ?: card.approximateBytes

    fun onTrimMemory(level: Int) {
        releaseEngine()
    }

    fun releaseEngine() {
        workOwner.retire {
        val previous = synchronized(evidenceGate) {
            engineGeneration.incrementAndGet()
            val pending = prepareJob
            prepareJob = null
            preparing.value = false
            runtimeEvidence.update { it.unloaded().copy(releaseRequested=true) }
            activeBackend.value = ""
            pending
        }
        // Connection-loss callbacks acquire evidenceGate from bindingGate. Never hold the
        // evidence lock while taking the client's binding lock in the opposite order.
        previous?.cancel()
        remoteClient.release()
        }
    }

    /** Supprime les poids du modèle choisi, ainsi que tout téléchargement partiel ou en attente. */
    fun deleteModel(): Boolean {
        pauseInstall()
        releaseEngine()
        val current = card
        // Lire le fichier en attente AVANT de supprimer son enregistrement : c'est lui qui
        // nomme les poids reçus mais pas encore confirmés. Dans l'autre ordre, un fichier de
        // deux gigaoctets restait orphelin sur le disque, invisible et jamais réutilisé.
        val orphan = readPending(current)?.let { File(directory, "$it.${extension(current)}") }
        val deleted = assistantModelFile(context, current)?.delete() ?: false
        partialFile(current).delete()
        assistantPendingFile(context, current).delete()
        orphan?.delete()
        assistantReceiptFile(context, current).delete()
        installError.value = null
        refreshStage()
        return deleted
    }

    // -----------------------------------------------------------------------------------------
    // Installation
    // -----------------------------------------------------------------------------------------

    private fun extension(model: LocalModelCard) = model.filename.substringAfterLast('.', "bin")

    /** Le téléchargement en cours de ce modèle. Un seul nom, pour que rien ne l'orpheline. */
    private fun partialFile(model: LocalModelCard) = File(directory, "${model.id}.part")

    private fun pendingRecord(model: LocalModelCard) = assistantPendingFile(context, model)

    private fun readPending(model: LocalModelCard): String? = runCatching {
        pendingRecord(model).takeIf { it.isFile }?.readText()?.substringBefore(':')?.trim()
            ?.takeIf { it.matches(Regex("[0-9a-f]{64}")) }
    }.getOrNull()

    /**
     * Confirme l'empreinte constatée. C'est **vous** qui l'avez comparée à celle publiée par le
     * dépôt ; l'application se contente de l'épingler et de la revérifier ensuite.
     */
    suspend fun confirmPendingDigest(expectedModelId: String = card.id, expectedDigest: String? = null): Boolean {
        currentCoroutineContext().ensureActive()
        val ticket=installOwner.capture(expectedModelId,currentCoroutineContext()[Job])
        val current = card
        if (current.id != expectedModelId) return false
        val accepted = withModelPublicationLock(pendingRecord(current)) {
            val record = pendingRecord(current).takeIf { it.isFile }?.readText()?.trim()
                ?: return@withModelPublicationLock false
            val digest = record.substringBefore(':')
            if (expectedDigest != null && digest != expectedDigest) return@withModelPublicationLock false
            val bytes = record.substringAfter(':', "").toLongOrNull() ?: return@withModelPublicationLock false
            if (!digest.matches(Regex("[0-9a-f]{64}")) || bytes <= 0) return@withModelPublicationLock false
            if (current.sha256 != null && (digest != current.sha256 || bytes != current.approximateBytes))
                return@withModelPublicationLock false
            val file = File(directory, "$digest.${extension(current)}")
            if (!verifyModelFile(file, bytes, digest)) return@withModelPublicationLock false
            if (card.id != current.id) return@withModelPublicationLock false
            withContext(kotlinx.coroutines.NonCancellable) {
                installOwner.ifCurrent(ticket) {
                    writeModelRecordAtomically(assistantReceiptFile(context, current), verifiedModelReceipt(digest, bytes, file))
                    pendingRecord(current).delete()
                }
            }
        }
        refreshStage()
        return accepted
    }

    /** Refuse l'empreinte constatée : le fichier est supprimé, rien n'est activé. */
    fun rejectPendingDigest() {
        pauseInstall()
        val current = card
        readPending(current)?.let { File(directory, "$it.${extension(current)}").delete() }
        pendingRecord(current).delete()
        refreshStage()
    }

    /**
     * Ce qu'il faut faire d'un fichier complet : le vérifier contre l'empreinte épinglée, ou
     * le mettre en attente de confirmation. Un seul endroit pour les deux chemins, parce que
     * c'est la décision de sécurité du fichier et qu'elle ne doit pas être écrite deux fois.
     */
    /**
     * Pose le fichier reçu, après vérification de son intégrité.
     *
     * Trois niveaux, du plus fort au plus faible, et l'écran dit lequel s'applique :
     *
     * 1. **Empreinte épinglée dans le code** ([LocalModelCard.sha256]). Inchangé.
     * 2. **Empreinte publiée par le dépôt** ([published], lue dans le listing par
     *    [RemoteModelListing]). Vérifiée **automatiquement** : aucune question n'est posée.
     *    C'est la correction d'un défaut réel — l'application affichait 64 caractères
     *    hexadécimaux et demandait de les comparer à ceux d'une page web, sur un téléphone.
     *    Personne ne fait cela : c'était une signature en blanc déguisée en contrôle.
     *    Ce que cette empreinte prouve : le fichier reçu est celui que le dépôt annonce — contre
     *    une coupure, une troncature, un fichier de remplacement. Elle ne prouve pas que le
     *    dépôt soit digne de confiance, puisqu'elle vient du même hôte. C'est strictement mieux
     *    qu'une comparaison à l'œil, et ce n'est pas présenté comme plus que cela.
     * 3. **Aucune empreinte publiée.** Repli sur la confirmation manuelle, comme avant.
     */
    private suspend fun placeCompletedFile(
        ticket:LocalModelInstallOwner.Ticket,
        model: LocalModelCard,
        source: File,
        digest: String,
        size: Long,
        published: String? = null,
    ) {
        currentCoroutineContext().ensureActive()
        installOwner.requireCurrent(ticket)
        check(card.id == model.id) { "Le modèle sélectionné a changé. Relance son installation." }
        if (model.sha256 != null) {
            require(size == model.approximateBytes && digest == model.sha256) {
                "Empreinte du modèle incorrecte : installation refusée."
            }
        } else if (published != null) {
            require(digest == published) {
                "Le fichier reçu ne correspond pas à l'empreinte publiée par le dépôt : " +
                    "installation refusée. Le téléchargement a probablement été altéré en " +
                    "chemin. Reprends-le."
            }
        }
        val trusted = model.sha256 != null || published != null
        adoptModelPayload(File(directory, "$digest.${extension(model)}"), source, size, digest,
            receipt = assistantReceiptFile(context, model).takeIf { trusted },
            pending = pendingRecord(model).takeUnless { trusted },checkActive={installOwner.requireCurrent(ticket)},
            publish={action->installOwner.current(ticket,action)})
        installOwner.current(ticket) {
        if (model.sha256 != null || published != null) {
            // Vérifié : le reçu est écrit et le modèle est utilisable tout de suite. Demander
            // une confirmation après avoir vérifié soi-même serait du théâtre.
            pendingRecord(model).delete()
            pendingDigest.value = null
            downloadStage.value = "installed"
        } else {
            // Aucune empreinte publiée : rien n'est activé, le modèle attend la comparaison.
            pendingDigest.value = digest
            downloadStage.value = "awaiting-confirmation"
        }
        }
    }

    /** SAF grants read access only to the explicitly selected file. Atomic install after full hash. */
    suspend fun importModel(uri: Uri, model: LocalModelCard = card) {
        currentCoroutineContext().ensureActive()
        val ticket=installOwner.capture(model.id,currentCoroutineContext()[Job])
        mutex.withLock {
        withContext(Dispatchers.IO) {
            ensureActive()
            installOwner.requireCurrent(ticket)
            check(card.id == model.id) { "Le modèle sélectionné a changé. Relance son installation." }
            val ceiling = model.sha256?.let { model.approximateBytes } ?: unpinnedCeilingBytes
            require(directory.usableSpace > ceiling.coerceAtMost(model.approximateBytes) + headroomBytes) {
                "Espace libre insuffisant pour installer « ${model.title} »."
            }
            val temporary = File(directory, "install.tmp")
            installOwner.current(ticket) {downloadStage.value = "verifying"}
            try {
                val digest = MessageDigest.getInstance("SHA-256")
                var size = 0L
                requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                    temporary.outputStream().use { output ->
                        val buffer = ByteArray(1024 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buffer)
                            installOwner.requireCurrent(ticket)
                            if (n < 0) break
                            size += n
                            require(size <= ceiling) { "Ce fichier ne correspond pas au modèle attendu." }
                            digest.update(buffer, 0, n)
                            output.write(buffer, 0, n)
                        }
                        output.fd.sync()
                    }
                }
                placeCompletedFile(
                    ticket,
                    model,
                    temporary,
                    digest.digest().joinToString("") { "%02x".format(it) },
                    size,
                )
            } catch (e: Exception) {
                if (e !is CancellationException) installOwner.ifCurrent(ticket) {downloadStage.value = "error"}
                throw e
            } finally { temporary.delete() }
        }
        }
    }

    /**
     * Le fichier que le dépôt propose réellement, constaté depuis l'appareil.
     *
     * Le nom de fichier d'une carte est une constante écrite dans ce dépôt, et
     * **l'environnement de développement de ce projet ne peut joindre aucun hébergeur de
     * modèles** : personne ne peut y vérifier qu'un fichier de ce nom existe. Un nom faux
     * traverse la relecture, les tests, le gate et le build signé, puis rend un 404 sur
     * l'appareil — et l'écran affiche « modèle non installé » pour toujours, sans jamais dire
     * que le nom était le problème.
     *
     * L'appareil, lui, joint le dépôt. On lui demande donc la liste réelle
     * ([RemoteModelListing], fonction pure et testée) et on choisit dedans. Une empreinte
     * épinglée est exclue de cette résolution : elle porte sur **un** fichier précis, et
     * changer de fichier rendrait la vérification sans objet.
     *
     * Échouer ici n'échoue pas l'installation : on retombe sur le nom déclaré, qui est le
     * comportement d'avant.
     */
    private suspend fun resolveRemoteFile(model: LocalModelCard,ticket:LocalModelInstallOwner.Ticket): RemoteModelFile? {
        if (model.sha256 != null) return null
        if (model.repository.isBlank() || model.host.isBlank()) return null
        installOwner.current(ticket) {downloadStage.value = "resolving"}
        var fatal: Throwable? = null
        val found = runCatching {
            val listing = URL("https://${model.host}/api/models/${model.repository}/tree/${model.revision}")
            val c = listing.openConnection() as HttpURLConnection
            transferConnection.set(c)
            try {
                currentCoroutineContext().ensureActive()
                c.instanceFollowRedirects = true
                c.connectTimeout = 15_000
                c.readTimeout = 20_000
                val code = c.responseCode
                if (code == 404) {
                    // Le dépôt lui-même est introuvable. Le dire ici vaut mieux que de laisser
                    // le téléchargement rendre un 404 sur un nom de fichier : la personne
                    // chercherait le fichier alors que c'est l'entrée de catalogue qui est
                    // fausse, et elle n'a aucun moyen de le savoir.
                    throw java.io.FileNotFoundException(
                        "Le dépôt « ${model.repository} » est introuvable. Cette entrée du " +
                            "catalogue n'est pas installable : choisis un autre modèle."
                    )
                }
                if (code != 200) return@runCatching null
                // Un listing est un petit document. Le borner empêche qu'une réponse
                // inattendue fasse grandir la mémoire de l'interface sans limite.
                val text = c.inputStream.use { com.programmesport.InputLimits.read(it, 512 * 1024).decodeToString(throwOnInvalidSequence = true) }
                RemoteModelListing.choose(
                    RemoteModelListing.parse(text), model.filename, model.approximateBytes,
                )
            } finally { transferConnection.compareAndSet(c, null); c.disconnect() }
        }.onFailure {
            if (it is CancellationException || com.programmesport.ScreenFailures.fatal(it)) throw it
            if (it is java.io.FileNotFoundException) fatal = it
        }.getOrNull()
        fatal?.let { throw it }
        return found
    }

    /**
     * Télécharge les poids publics du modèle choisi. Aucun texte, aucun journal, aucune donnée
     * personnelle ne part : c'est une requête HTTP vers un dépôt public, sans compte.
     *
     * Chaque refus porte désormais une phrase. Avant ce cycle ils étaient tous écrits
     * `require(condition)` sans message, donc tous rendus « Failed requirement. », donc tous
     * affichés comme le même écran indifférencié — sur un produit dont le défaut numéro un,
     * dix bêtas durant, a été de ne pas savoir pourquoi l'installation ne se faisait pas.
     */
    suspend fun downloadModel(model: LocalModelCard = card) {
        currentCoroutineContext().ensureActive()
        val ticket=installOwner.capture(model.id,currentCoroutineContext()[Job])
        mutex.withLock {
        withContext(Dispatchers.IO) {
            ensureActive()
            installOwner.requireCurrent(ticket)
            check(card.id == model.id) { "Le modèle sélectionné a changé. Relance son installation." }
            val existing = assistantModelFile(context, model)
            val expectedBytes = assistantExpectedBytes(context, model)
            val expectedDigest = assistantExpectedDigest(context, model)
            if (existing != null && expectedBytes != null && expectedDigest != null) {
                installOwner.current(ticket) {downloadStage.value = "verifying"}
                if (verifyModelWithReceipt(existing, expectedBytes, expectedDigest, assistantReceiptFile(context, model))) {
                    ensureActive()
                    check(card.id == model.id) { "Le modèle sélectionné a changé. Relance son installation." }
                    installOwner.current(ticket) {partialFile(model).delete();downloadStage.value = "installed"}
                    return@withContext
                }
            }
            require(model.installable) {
                "« ${model.title} » n'est pas installable dans cette version : ${model.blocker}"
            }
            val remote = resolveRemoteFile(model,ticket)
            ensureActive()
            installOwner.requireCurrent(ticket)
            check(card.id == model.id) { "Le modèle sélectionné a changé. Relance son installation." }
            installOwner.current(ticket) {resolved = remote}
            val remoteName = remote?.path ?: model.filename
            val announced = remote?.sizeBytes?.takeIf { it > 0 } ?: model.approximateBytes
            // A process can stop after the payload rename but before its receipt. The
            // repository's published identity can recover that file before any download.
            val publishedDigest = model.sha256 ?: remote?.sha256
            if (publishedDigest != null) {
                val recovered = File(directory, "$publishedDigest.${extension(model)}")
                val recoveredSize = if (model.sha256 != null) model.approximateBytes
                    else remote?.sizeBytes?.takeIf { it > 0 } ?: recovered.length()
                installOwner.current(ticket) {downloadStage.value = "verifying"}
                if (recoveredSize in 1..unpinnedCeilingBytes && recovered.isFile) {
                    val reused = try {
                        adoptModelPayload(recovered, recovered, recoveredSize, publishedDigest,
                            receipt = assistantReceiptFile(context, model),checkActive={installOwner.requireCurrent(ticket)},
                            publish={action->installOwner.current(ticket,action)})
                        true
                    } catch (_: IllegalArgumentException) { false }
                    if (reused) {
                        ensureActive()
                        check(card.id == model.id) { "Le modèle sélectionné a changé. Relance son installation." }
                        installOwner.current(ticket) {
                            partialFile(model).delete();pendingRecord(model).delete()
                            pendingDigest.value = null;downloadStage.value = "installed"
                        }
                        return@withContext
                    }
                }
            }
            val address = requireNotNull(
                model.downloadUrl()?.let { declared ->
                    if (remoteName == model.filename) declared
                    else "https://${model.host}/${model.repository}/resolve/${model.revision}/$remoteName"
                }
            ) { "Ce modèle n'a aucune adresse de téléchargement : rien à installer." }
            // La taille n'est un plafond exact que lorsque l'empreinte est épinglée. Sinon,
            // elle est indicative et seul le plafond absolu borne l'écriture sur disque.
            val ceiling = model.sha256?.let { model.approximateBytes } ?: unpinnedCeilingBytes
            val partial = partialFile(model)
            require(partial.length() <= ceiling) {
                "Le téléchargement en cours dépasse la taille attendue. Efface-le et recommence."
            }
            require(directory.usableSpace > announced - partial.length() + headroomBytes) {
                "Espace libre insuffisant : il manque environ " +
                    "${(announced - partial.length() + headroomBytes - directory.usableSpace) / (1024 * 1024)} Mo."
            }
            installOwner.current(ticket) {downloadStage.value = "downloading"}
            var url = URL(address)
            var connection: HttpURLConnection? = null
            try {
                var redirects = 0
                var complete = false
                while (!complete) {
                    ensureActive()
                    // L'hôte autorisé vient de la carte, pas d'une constante : une entrée de
                    // catalogue ne peut pas faire sortir le téléchargement de son propre domaine.
                    require(
                        url.protocol == "https" &&
                            (url.host == model.host ||
                                url.host.endsWith(".${model.host}") ||
                                url.host.endsWith(".hf.co"))
                    ) { "Le dépôt renvoie vers un hôte que l'application n'autorise pas (${url.host})." }
                    val c = url.openConnection() as HttpURLConnection
                    transferConnection.set(c)
                    ensureActive()
                    connection = c; c.instanceFollowRedirects = false; c.connectTimeout = 30000; c.readTimeout = 120000
                    if (partial.length() > 0) c.setRequestProperty("Range", "bytes=${partial.length()}-")
                    val code = c.responseCode
                    if (code in setOf(301, 302, 303, 307, 308)) {
                        require(++redirects <= 6) { "Le dépôt renvoie en boucle : téléchargement abandonné." }
                        val next = requireNotNull(c.getHeaderField("Location")) {
                            "Le dépôt annonce une redirection sans destination."
                        }
                        url = URL(url, next); c.disconnect(); continue
                    }
                    // 416 : le serveur refuse la reprise parce que le partiel est déjà complet
                    // ou incohérent. Le redemander en entier vaut mieux que rendre l'écran
                    // définitivement bloqué sur un fichier qu'on ne peut plus ni finir ni voir.
                    if (code == 416 && partial.length() > 0) {
                        installOwner.current(ticket) {partial.delete();downloadBytes.value = 0L}; c.disconnect(); continue
                    }
                    require(code == 200 || code == 206) {
                        if (code == 401 || code == 403)
                            "Le dépôt refuse l'accès à ce fichier (HTTP $code). Ce modèle demande peut-être une acceptation de licence sur $remoteName."
                        else if (code == 404)
                            "Le dépôt ne contient aucun fichier « $remoteName » (HTTP 404). Choisis un autre modèle."
                        else "Le dépôt a répondu HTTP $code. Reprends plus tard."
                    }
                    val append = code == 206
                    val range = if (append) Regex("bytes ([0-9]+)-([0-9]+)/([0-9]+)")
                        .matchEntire(c.getHeaderField("Content-Range").orEmpty())?.groupValues
                        ?.drop(1)?.map { it.toLongOrNull() } else null
                    if (append) require(range != null && range.all { it != null } &&
                        range[0] == partial.length() && range[1]!! >= range[0]!! && range[2]!! > range[1]!! && range[2]!! <= ceiling) {
                        "Le dépôt ne reprend pas ce téléchargement où il s'était arrêté. Efface-le et recommence."
                    }
                    val responseBytes = c.contentLengthLong
                    var size = if (append) partial.length() else 0L
                    val beganAt = size
                    installOwner.current(ticket) {downloadBytes.value = size}
                    c.inputStream.use { input -> FileOutputStream(partial, append).use { output ->
                        val buffer = ByteArray(1024 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buffer); installOwner.requireCurrent(ticket); if (n < 0) break
                            size += n
                            require(size <= ceiling) {
                                "Le fichier reçu dépasse la taille attendue : téléchargement interrompu."
                            }
                            output.write(buffer, 0, n); installOwner.current(ticket) {downloadBytes.value = size}
                        }
                        output.fd.sync()
                    } }
                    require(responseBytes < 0 || size - beganAt == responseBytes) {
                        "Le téléchargement est incomplet. Reprends pour recevoir les octets manquants."
                    }
                    if (append) require(size == range!![1]!! + 1) {
                        "Le téléchargement est incomplet. Reprends pour recevoir les octets manquants."
                    }
                    complete = !append || size == range!![2]
                    transferConnection.compareAndSet(c, null); c.disconnect()
                }
                if (model.sha256 != null) require(partial.length() == model.approximateBytes) {
                    "Le fichier reçu ne fait pas la taille attendue : installation refusée."
                }
                require(partial.length() > 0) { "Le dépôt n'a envoyé aucun octet." }
                installOwner.current(ticket) {downloadStage.value = "verifying"}
                val digest = MessageDigest.getInstance("SHA-256")
                partial.inputStream().use { input ->
                    val buffer = ByteArray(1024 * 1024)
                    while (true) { coroutineContext.ensureActive(); val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
                }
                placeCompletedFile(
                    ticket,
                    model,
                    partial,
                    digest.digest().joinToString("") { "%02x".format(it) },
                    partial.length(),
                    // L'empreinte que le dépôt publie à côté du fichier, quand il en publie une.
                    // Elle rend la vérification automatique et supprime la question posée à la
                    // personne — qui ne pouvait pas y répondre sérieusement.
                    published = remote?.sha256,
                )
            } catch (e: Exception) {
                if (e !is CancellationException) installOwner.ifCurrent(ticket) {downloadStage.value = "error"}
                throw e
            } finally { connection?.let { transferConnection.compareAndSet(it, null); it.disconnect() } }
        }
        }
    }

    // -----------------------------------------------------------------------------------------
    // Exécution
    // -----------------------------------------------------------------------------------------

    /**
     * Reads what the OS says about memory. The decision itself is [InferenceMemoryPolicy], a
     * pure function in engine-core, so it is unit-tested with realistic device figures instead
     * of being trusted inside an Android class.
     *
     * The 0.33 rule required `availMem >= model file size + 512 MB` (~4 GiB) and therefore
     * refused the local model on a perfectly healthy phone — the cause of the "compréhension
     * déterministe" reported during the recette. See docs/DIAGNOSTIC-RECETTE-0.33.md, defect B.
     */
    private fun memoryVerdict(): MemoryVerdict {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
            ?: return MemoryVerdict.Allow
        return try {
            val info = android.app.ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(info)
            InferenceMemoryPolicy.decide(
                SystemMemorySnapshot(
                    availableBytes = info.availMem,
                    totalBytes = info.totalMem,
                    lowMemoryThresholdBytes = info.threshold,
                    systemLowMemory = info.lowMemory,
                )
            )
        } catch (_: Throwable) {
            MemoryVerdict.Allow
        }
    }

    /**
     * Which memory profile the local model runs under. Read at each turn rather than captured,
     * so changing it in Settings takes effect on the next reply instead of at the next launch.
     */
    var budget: InferenceBudget = InferenceBudgets.default

    /**
     * Ce que le pipeline doit connaitre pour dimensionner la requete (AssistantPromptBudget) —
     * **ramené à ce que le fichier de modèle accepte**.
     *
     * Un `.litertlm` est construit avec un cache KV de taille fixe. Demander plus empêche le
     * moteur de s'ouvrir, et l'écran affiche « moteur non démarré » : indiscernable d'une mort
     * pour pression mémoire, qui est la confusion exacte que ce projet paie depuis plusieurs
     * cycles. Un profil trop large pour un petit modèle n'est plus une panne, c'est une demande
     * plus modeste.
     */
    val contextBudget: InferenceBudget
        get() = InferenceBudgets.clampTo(budget, card.maxContextTokens)

    /** « auto », « cpu » ou « gpu » — lu dans les réglages à chaque tour par l'écran. */
    @Volatile var backendPreference: String = NativeInferenceEngine.BACKEND_AUTO

    /** Préparation en cours ou terminée : l'écran affiche « Préparation du modèle… » d'ici là. */
    val preparing = MutableStateFlow(false)

    private val prepareScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var prepareJob: Job? = null // owned by evidenceGate, not by a screen composition
    private val workOwner = LocalInferenceWorkOwner(prepareScope, release = ::releaseEngine)

    private fun checkUsable() {
        val model = card
        if (!model.runtime.compiledIn) throw LocalInferenceUnavailable(
            AssistantFallbackReason.MODEL_NOT_INSTALLED,
            "Le moteur « ${model.runtime.label} » n'est pas embarqué dans cette version.",
        )
        if (!installed()) {
            val file = assistantModelFile(context, model)
            val reason = if (file?.isFile == true) AssistantFallbackReason.MODEL_FILE_ALTERED
                else AssistantFallbackReason.MODEL_NOT_INSTALLED
            throw LocalInferenceUnavailable(reason, if (file?.isFile == true)
                "Le fichier du modèle est présent mais sa taille a changé. Vérifie ou répare son installation."
                else "Modèle local absent.")
        }
        (memoryVerdict() as? MemoryVerdict.Refuse)?.let {
            throw LocalInferenceUnavailable(it.reason, it.message)
        }
    }

    /**
     * Un tour de conversation, diffusé. Le délai appartient au profil mémoire ; le processus
     * d'inférence l'applique lui-même et interrompt la génération au-delà.
     */
    /** Capture before a suspended context read or narration lock, not only at native entry. */
    fun requestGeneration():Long=workOwner.generation()
    fun backendForGeneration(expectedGeneration:Long=requestGeneration()):LocalChatBackend = object:LocalChatBackend {
        override val modelId:String get()=this@LocalAssistantRuntime.modelId
        override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply =
            chatOwned(conversation,message,onChunk,expectedGeneration)
        override fun forget() = workOwner.ifGeneration(expectedGeneration) {this@LocalAssistantRuntime.forget()}
    }

    override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply =
        chatOwned(conversation,message,onChunk,null)

    private suspend fun chatOwned(conversation:ChatConversation,message:String,onChunk:(String)->Unit,
        expectedGeneration:Long?):ChatReply {
        val ticket = workOwner.begin(expectedGeneration)
        try { return withContext(Dispatchers.Default) {
            workOwner.requireCurrent(ticket)
            val (generation, identity) = synchronized(evidenceGate) {
                refreshEvidence()
                engineGeneration.get() to assistantModelIdentity(context,card)
            }
            try {
                checkUsable()
                val expected = identity ?: throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_NOT_INSTALLED,"Modèle local absent.")
                val transportGeneration = workOwner.current(ticket) { remoteClient.requestGeneration() }
                val wire = remoteClient.chat(conversation, message, contextBudget, backendPreference, contextBudget.maxOutputToken,
                    expected, expectedGeneration = transportGeneration) {
                    if (workOwner.isCurrent(ticket) && engineGeneration.get() == generation) onChunk(it)
                }
                currentCoroutineContext().ensureActive()
                workOwner.requireCurrent(ticket)
                if (wire.stopped && wire.backend.isBlank()) {
                    // Stop before native entry is not evidence of a loaded/operational model.
                    if (engineGeneration.get() != generation) throw CancellationException("Local inference retired")
                } else if (!recordSuccess(generation,wire.backend,wire.backendNote,!wire.stopped && wire.text.isNotBlank()))
                    throw CancellationException("Local inference retired")
                wire.toDomain()
            } catch (failure: kotlinx.coroutines.TimeoutCancellationException) {
                recordFailure(generation, AssistantFallbackReason.TIMEOUT)
                throw failure
            } catch (failure: CancellationException) {
                if (workOwner.isLatest(ticket)) recordFailure(generation, AssistantFallbackReason.NONE)
                throw failure
            } catch (failure: LocalInferenceUnavailable) {
                // An intentional GPS/lifecycle release is cancellation, not permission to
                // allocate the fallback model. A genuine process death can still use Nano.
                workOwner.requireCurrent(ticket)
                recordFailure(generation, failure.reason)
                throw failure
            }
        } } finally { workOwner.finish(ticket) }
    }

    override fun forget() {
        workOwner.retire {
        val previous = synchronized(evidenceGate) {
            // A preparation belongs to its conversation too. A late acknowledgement must
            // not repopulate the new thread's runtime state after a switch or consent change.
            engineGeneration.incrementAndGet()
            val pending = prepareJob
            prepareJob = null
            preparing.value = false
            // MSG_FORGET closes the native engine as well as its conversation.
            // Closing a thread cannot clear an observed failure such as a refused file digest.
            runtimeEvidence.update { it.unloaded(it.failure).copy(releaseRequested=true) }
            activeBackend.value = ""
            pending
        }
        previous?.cancel()
        remoteClient.forget()
        }
    }

    /** Arrête la génération en cours : la réponse déjà écrite est gardée, marquée interrompue. */
    fun stop() = remoteClient.cancelChat()

    /** Oublie les échecs GPU consignés sur cet appareil. */
    fun resetGpu() = remoteClient.resetGpu()

    /**
     * Ouvre le moteur et préremplit la préface pendant que la personne écrit. Sans effet si le
     * modèle n'est pas installé ou si une préparation tourne déjà ; un échec n'est pas montré
     * ici — le tour suivant le rencontrera avec sa cause exacte.
     */
    fun prepare(conversation: ChatConversation,expectedGeneration:Long?=null) {
        val ticket = workOwner.begin(expectedGeneration)
        val request = synchronized(evidenceGate) {
            if (!installed() || prepareJob != null) return@synchronized null
            refreshEvidence()
            val generation = engineGeneration.get()
            val identity = assistantModelIdentity(context,card) ?: return@synchronized null
            preparing.value = true
            prepareScope.launch(start = CoroutineStart.LAZY) {
            try {
                ensureActive()
                workOwner.requireCurrent(ticket)
                synchronized(evidenceGate) {
                    if (engineGeneration.get() != generation) throw CancellationException("Preparation retired")
                }
                checkUsable()
                val transportGeneration = workOwner.current(ticket) { remoteClient.requestGeneration() }
                val ready = remoteClient.prepare(conversation, contextBudget, backendPreference, contextBudget.maxOutputToken,
                    identity, expectedGeneration = transportGeneration)
                workOwner.requireCurrent(ticket)
                recordSuccess(generation,ready.backend,ready.backendNote,false)
            } catch (e: CancellationException) {
                if (workOwner.isLatest(ticket)) recordFailure(generation, AssistantFallbackReason.NONE)
                throw e
            } catch (t: Throwable) {
                if (ScreenFailures.fatal(t)) throw t
                recordFailure(generation, (t as? LocalInferenceUnavailable)?.reason ?: AssistantFallbackReason.UNKNOWN)
                synchronized(evidenceGate) {
                    if(engineGeneration.get()==generation)backendNote.value = "Préparation interrompue : ${runtimeEvidence.value.failureFr()}"
                }
            } finally {
                val currentJob = currentCoroutineContext()[Job]
                synchronized(evidenceGate) {
                    if (prepareJob === currentJob) { prepareJob = null; preparing.value = false }
                }
                workOwner.finish(ticket)
            }
            }.also { prepareJob = it }
        }
        if (request == null) workOwner.finish(ticket) else request.start()
    }

    /**
     * Galaxy recette, point 1: before touching the Assistant pipeline again, find out whether
     * the model itself works at all. Deliberately bypasses [memoryVerdict] and the production
     * timeout — both are part of *our* pipeline, not the model, and applying them here would
     * just reproduce the same "Repli déterministe · délai dépassé" the recette already reported
     * instead of answering the question it actually asked. `timeoutMs` defaults far above the
     * production budget so a slow-but-working model is distinguishable from a stuck one.
     */
    suspend fun rawSmokeTest(
        prompt: String,
        timeoutMs: Long = 90_000L,
        budget: InferenceBudget = this.budget,
        system: String? = null,
    ): RawInferenceMetrics {
        val ticket = workOwner.begin()
        try {
        // Le même plafond qu'en production : un test brut qui demanderait une fenêtre que le
        // fichier n'accepte pas échouerait à l'ouverture du moteur et accuserait le modèle
        // d'une limite qui vient de nous. C'est précisément le genre d'écart entre le test et
        // le produit qui a rendu trois cycles de rapports contradictoires.
        val transportGeneration = workOwner.current(ticket) { remoteClient.requestGeneration() }
        return remoteClient.rawInfer(prompt, timeoutMs, InferenceBudgets.clampTo(budget, card.maxContextTokens), system,
            backendPreference, expectedGeneration = transportGeneration).also { workOwner.requireCurrent(ticket) }
        } finally { workOwner.finish(ticket) }
    }

    /** Le catalogue, tel que l'interface doit le présenter. Une donnée, pas une décision. */
    fun catalogue(): List<LocalModelCard> = LocalModels.all
}
