package com.programmesport.adaptive

import android.content.Context
import java.io.File

/** Shared between the UI process (download/import/delete) and the isolated :inference
 *  process (native engine only). Files under noBackupFilesDir are UID-scoped, not
 *  process-scoped, so both processes see the same installed model transparently. */
internal fun assistantModelDirectory(context: Context): File =
    File(context.noBackupFilesDir, "assistant-models").apply { mkdirs() }

internal fun assistantSelectedModel(): LocalModelDescriptor = LocalModelCatalogue.candidates.first()

internal fun assistantModelFile(context: Context): File =
    File(assistantModelDirectory(context), assistantSelectedModel().sha256 + ".litertlm")

internal fun assistantReceiptFile(context: Context): File =
    File(assistantModelDirectory(context), assistantSelectedModel().sha256 + ".receipt")
