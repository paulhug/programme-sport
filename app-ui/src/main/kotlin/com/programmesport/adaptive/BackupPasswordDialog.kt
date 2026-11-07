package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

@Composable
fun BackupPasswordDialog(
    create: Boolean,
    busy: Boolean,
    dismiss: () -> Unit,
    error: String? = null,
    submit: (CharArray) -> Unit,
) = ScopedBackupPasswordDialog(create,busy,dismiss,submit,
    "Saisis le mot de passe de cette sauvegarde. Le journal sera vérifié avant tout ajout. Les données locales plus récentes seront conservées.", error)

@Composable
internal fun ScopedBackupPasswordDialog(
    create: Boolean,
    busy: Boolean,
    dismiss: () -> Unit,
    submit: (CharArray) -> Unit,
    restoreExplanation: String,
    error: String? = null,
) {
    // Deliberately not rememberSaveable: passwords must never reach saved instance state.
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    val valid = password.length in 12..256 && (!create || password == confirmation)
    Dialog(onDismissRequest={if(!busy)dismiss()},properties=DialogProperties(
        securePolicy=androidx.compose.ui.window.SecureFlagPolicy.SecureOn,usePlatformDefaultWidth=false)) {
        BoxWithConstraints(Modifier.fillMaxSize().imePadding().padding(12.dp),contentAlignment=Alignment.Center) {
            Surface(Modifier.fillMaxWidth().heightIn(max=maxHeight*.9f),shape=MaterialTheme.shapes.extraLarge,color=MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                    Icon(SportIcons.Archive,null,Modifier.size(32.dp),tint=MaterialTheme.colorScheme.primary)
                    Text(if(create)"Protéger la sauvegarde" else "Ouvrir la sauvegarde",style=MaterialTheme.typography.headlineSmall)
                    Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                        Text(if(create)"Choisis un mot de passe de 12 à 256 caractères, par exemple une longue phrase. Conserve-le séparément : il ne peut pas être récupéré par l’application." else restoreExplanation)
                        OutlinedTextField(password,{if(it.length<=256)password=it},modifier=Modifier.fillMaxWidth(),
                            label={Text("Mot de passe")},enabled=!busy,singleLine=true,shape=RoundedCornerShape(18.dp),
                            visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
                        if(create)OutlinedTextField(confirmation,{if(it.length<=256)confirmation=it},modifier=Modifier.fillMaxWidth(),
                            label={Text("Confirmer le mot de passe")},enabled=!busy,singleLine=true,shape=RoundedCornerShape(18.dp),
                            visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
                        if(error==null && !valid)Text(if(password.length !in 12..256)"Saisis au moins 12 caractères." else "Les deux mots de passe doivent correspondre.",style=MaterialTheme.typography.bodySmall)
                        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    // A refusal must remain visible even when the focused field scrolled the content.
                    if(error!=null)Text(error,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error)
                    Button(enabled=valid && !busy,onClick={
                        // Keep the in-memory input for a refused attempt. Success or dismissal
                        // removes this dialog and its non-saveable state; the caller wipes chars.
                        submit(password.toCharArray())
                    },modifier=Modifier.fillMaxWidth()) { Text(if(create)"Choisir le fichier" else "Déchiffrer et vérifier") }
                    TextButton(enabled=!busy,onClick=dismiss) { Text("Annuler") }
                }
            }
        }
    }
}
