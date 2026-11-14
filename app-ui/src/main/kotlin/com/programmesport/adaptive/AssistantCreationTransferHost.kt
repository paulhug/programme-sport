package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch

/** Root opens the actual existing creator first. A different draft is replaced only by this gesture. */
@Composable internal fun AssistantCreationTransferHost(vm: AppModel, token: String,
    contextRequest: () -> Long, currentToken: () -> String?, dismiss: () -> Unit) {
    val offer = remember(token) { AssistantCreationHandoff.decode(token) }
    if (offer == null) { LaunchedEffect(token) { dismiss() }; return }
    val controller = vm.ambitionAtelier
    val ready by controller.creationInputReady.collectAsState()
    val scene by controller.presentation.collectAsState()
    val configuration by controller.configuration.collectAsState()
    val conversation by vm.assistantConversation.collectAsState()
    val dataEpoch by vm.dataEpoch.collectAsState()
    val ownerEpoch = remember(token) { vm.dataEpoch.value }
    val ownerContext = remember(token) { contextRequest() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lock by rememberUpdatedState(LocalAppLock.current)
    val lease = remember(token) { vm.repo.beginAssistantCommit(offer.conversation, send = false) }
    var closed by remember(token) { mutableStateOf(false) }
    var error by remember(token) { mutableStateOf<String?>(null) }
    val gate = remember(token) { AssistantOutdoorActionGate() }
    val scope = rememberCoroutineScope()
    fun active() = !closed && currentToken() == token && vm.assistantConversation.value == offer.conversation &&
        vm.dataEpoch.value == ownerEpoch && contextRequest() == ownerContext && lock?.state?.locked != true &&
        lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
    fun close() { closed = true; dismiss() }
    DisposableEffect(token, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event in setOf(Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY)) close()
        }
        lifecycle.addObserver(observer)
        onDispose { closed = true; lifecycle.removeObserver(observer); vm.repo.closeAssistantCommit(lease) }
    }
    LaunchedEffect(conversation, dataEpoch, lock?.state?.locked) { if (!active()) close() }
    fun transfer(expected: String, expectedConfiguration: com.programmesport.AmbitionConfiguration?,
        expectedStep: com.programmesport.experience.ambition.AtelierStep, expectedConfirmed: Boolean) { scope.launch {
        val result = gate.run(::active, { AssistantCreationHandoff.current(vm.repo, vm.pack, offer, lease, ::active) }) {
            val current = controller.presentation.value
            if (current.phrase != expected || controller.configuration.value != expectedConfiguration ||
                current.currentStep != expectedStep || current.understanding.confirmed != expectedConfirmed)
                error = "Le brouillon ou ses conditions ont changé. Relis-les avant de choisir."
            else if (expected == offer.phrase) close() // A return never clears existing protocol choices.
            else if (controller.acceptAssistantPhrase(expected, offer.phrase)) close()
            else error = "Le brouillon a changé. Relis son contenu avant de choisir."
        }
        if (result == AssistantOutdoorActionGate.Result.STALE && active()) error = "La proposition a changé. Reprends depuis son message courant."
    } }
    // An empty or identical draft needs no replacement approval. Restoration readiness is explicit.
    LaunchedEffect(ready, scene.phrase, configuration, scene.currentStep, scene.understanding.confirmed) {
        if (ready && (scene.phrase.isBlank() && configuration == null || scene.phrase == offer.phrase) && active())
            transfer(scene.phrase, configuration, scene.currentStep, scene.understanding.confirmed)
    }
    val allowed = active()
    LaunchedEffect(allowed) { if (!allowed) close() }
    if (!allowed) return
    if (ready && (scene.phrase.isNotBlank() || configuration != null) && scene.phrase != offer.phrase || error != null) {
        val expected = scene.phrase
        val expectedConfiguration = configuration
        val expectedStep = scene.currentStep
        val expectedConfirmed = scene.understanding.confirmed
        AlertDialog(onDismissRequest = ::close, modifier = Modifier.testTag("assistant-creation-transfer"),
            title = { Text(if (expected.isBlank() && error != null) "Proposition à relire" else "Un brouillon est déjà ouvert") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Brouillon actuel :\n$expected")
                if (expectedConfiguration != null) Text("Ses conditions de protocole sont conservées si tu gardes ce brouillon. Elles seront relues depuis la nouvelle phrase si tu la choisis.")
                Text("Phrase proposée par ton message :\n${offer.phrase}")
                Text("Ce choix prépare seulement le brouillon. L’adoption du programme restera à vérifier et confirmer dans Créer.")
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            } },
            confirmButton = { TextButton({ transfer(expected, expectedConfiguration, expectedStep, expectedConfirmed) }, enabled = ready,
                modifier = Modifier.testTag("assistant-creation-use-phrase")) { Text("Utiliser cette phrase") } },
            dismissButton = { TextButton(::close, modifier = Modifier.testTag("assistant-creation-keep-draft")) { Text("Garder mon brouillon") } })
    }
}
