package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

@Composable
fun BackupPasswordDialog(
    create: Boolean,
    busy: Boolean,
    dismiss: () -> Unit,
    submit: (CharArray) -> Unit,
) {
    // Deliberately not rememberSaveable: passwords must never reach saved instance state.
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    val valid = password.length in 12..256 && (!create || password == confirmation)
    AlertDialog(
        onDismissRequest = { if (!busy) dismiss() },
        properties =
            DialogProperties(securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn),
        title = { Text(if (create) "Protéger la sauvegarde" else "Ouvrir la sauvegarde") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (create)
                        "Choisissez un mot de passe de 12 à 256 caractères, par exemple une longue phrase. Conservez-le séparément : il ne peut pas être récupéré par l’application."
                    else
                        "Saisissez le mot de passe de cette sauvegarde. Le journal sera vérifié avant toute proposition de remplacement."
                )
                OutlinedTextField(
                    password,
                    { if (it.length <= 256) password = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Mot de passe") },
                    enabled = !busy,
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                if (create)
                    OutlinedTextField(
                        confirmation,
                        { if (it.length <= 256) confirmation = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Confirmer le mot de passe") },
                        enabled = !busy,
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    )
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid && !busy,
                onClick = {
                    val chars = password.toCharArray()
                    password = ""
                    confirmation = ""
                    submit(chars)
                },
            ) {
                Text(if (create) "Choisir le fichier" else "Déchiffrer et vérifier")
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = dismiss) { Text("Annuler") } },
    )
}
