# Preview CI109 sur l’AVD D56

Source `225daf2ff05bc21e12a8c02102e4ad3ae0ad4ce9`, recette 109, Android 15/API 35, AVD conservé `D56_PREVIEW_TRANSFER_API35`.

APK de 175 687 096 octets, SHA-256 `c387075155c3e0e6a590286c53e18d8b8707426aa85d36e87fcec788f9e331b5`, certificat Preview `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`. Identité, signature locale, SHA incorporé au DEX et empreinte après installation vérifiés.

[Accueil ouvert](accueil.png) et [carte OpenFreeMap chargée](carte.png).

Première installation du package Preview à côté de D20. La sauvegarde D20 conservée fait 4 127 octets, SHA-256 `0603776275f0967c634c18d9b41004571c1dedd9b95634c3c5c27058a52cf9dd`, identique au reçu du 6 novembre.

## Restauration bloquée

Gestion des données → Vérifier et restaurer une sauvegarde → sélection du fichier dans le sélecteur Android → saisie du mot de passe local de fixture → Déchiffrer et vérifier.

Le dialogue revient à un champ vide avec « Saisissez au moins 12 caractères ». Aucun aperçu de restauration ni demande d’authentification de confirmation n’est apparu. Une seconde tentative avec le même mot de passe local a donné le même résultat. Le journal Preview affiche ensuite zéro entrée.

La cause du refus reste à établir. Aucun mot de passe ni code n’est inclus dans les preuves. La persistance après restauration ne peut pas être qualifiée sur ce passage. La fixture et son export sont conservés. Le passage S21+ attend la validation AVD.
