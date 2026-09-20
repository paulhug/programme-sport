package com.programmesport.adaptive

import android.content.Context
import java.io.File

/** Shared between the UI process (download/import/delete) and the isolated :inference
 *  process (native engine only). Files under noBackupFilesDir are UID-scoped, not
 *  process-scoped, so both processes see the same installed model transparently. */
internal fun assistantModelDirectory(context: Context): File =
    File(context.noBackupFilesDir, "assistant-models").apply { mkdirs() }

/**
 * The one model this build offers. `candidates` is already a list — architecture-ready for a
 * second entry (a smaller Gemma variant, an AICore-backed option, …) — but this cycle does not
 * add one: doing so would mean pinning a repository/revision/SHA-256 this development
 * environment cannot reach to verify (huggingface.co is outside its egress policy), and
 * publishing an unverified digest as a model source is exactly the kind of unverified provenance
 * `DECISIONS.md` forbids. What *does* ship this cycle: `Settings.localAssistantEnabled` (see
 * [SettingsScreen]) makes the local model a first-class optional choice rather than something to
 * keep running at any cost — audited after the 0.34 recette, where it produced
 * ENGINE_PROCESS_LOST/TIMEOUT on device and no usable reply. Turning it off costs nothing: the
 * deterministic engine, including [com.programmesport.FollowUpQueries], remains the source of
 * truth either way. Adding a second candidate later only needs a verified descriptor here and a
 * picker in Settings; nothing else in this file changes.
 */
internal fun assistantSelectedModel(): LocalModelDescriptor = LocalModelCatalogue.candidates.first()

internal fun assistantModelFile(context: Context): File =
    File(assistantModelDirectory(context), assistantSelectedModel().sha256 + ".litertlm")

internal fun assistantReceiptFile(context: Context): File =
    File(assistantModelDirectory(context), assistantSelectedModel().sha256 + ".receipt")
