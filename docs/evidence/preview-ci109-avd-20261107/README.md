# Preview CI109 sur l’AVD D56

Source `225daf2ff05bc21e12a8c02102e4ad3ae0ad4ce9`, recette 109, Android 15/API 35, AVD conservé `D56_PREVIEW_TRANSFER_API35`.

APK de 175 687 096 octets, SHA-256 `c387075155c3e0e6a590286c53e18d8b8707426aa85d36e87fcec788f9e331b5`, certificat Preview `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`. Identité, signature locale, SHA incorporé au DEX et empreinte après installation vérifiés.

[Accueil ouvert](accueil.png) et [carte OpenFreeMap chargée](carte.png).

Première installation du package Preview à côté de D20. La sauvegarde D20 conservée fait 4 127 octets, SHA-256 `0603776275f0967c634c18d9b41004571c1dedd9b95634c3c5c27058a52cf9dd`, identique au reçu du 6 novembre.

## Restauration et persistance réussies

Gestion des données → Vérifier et restaurer une sauvegarde → sélection du fichier dans le sélecteur Android → saisie du mot de passe local de fixture → Déchiffrer et vérifier.

Le premier relevé a conclu trop tôt à un refus. Le champ est vidé et « Saisissez au moins 12 caractères » reste affiché pendant le déchiffrement. Ce constat a été rectifié dans le commentaire #347/6705546096.

L’observation complète sur Preview montre une progression avec les boutons Déchiffrer et Annuler désactivés au relevé 0,55–3,90 s. L’aperçu « 5 événements valides, format 18 » apparaît au relevé 4,92–8,18 s. Le même fichier et secret ouvrent aussi l’aperçu dans D20, puis Annuler a laissé son journal intact.

La restauration dans Preview a été confirmée puis authentifiée par le code Android de la fixture. Après arrêt et relance de Preview, [Musculation de 17 minutes](apres-restauration-relance.png) et [D56 Objectif synthetique](objectif-apres-relance.png) sont présents. Restauration et persistance PASS sur le SHA inchangé.

La fixture, D20 et son export sont conservés. Aucun mot de passe ni code n’est inclus dans les preuves. Le passage S21+ attend son prochain feu vert.
