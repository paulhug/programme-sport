# Demande de recette interne D-20 — CW029/CW030

**Aucune nouvelle APK à remettre au propriétaire.** Une seule recette interne de ces corrections, indépendante de C4, sans succession de micro-bêtas.
Code Debug compilé : `0c770fbba62b0a670d42deec0db4aa8a85cc6360`, branche `codex/s25-cw-ux27-029-20261102` ; version **59 / 0.48.1-cw029**, package `com.programmesport.adaptive.debug`.
Identité et empreinte internes : [INTERNE.json](INTERNE.json). SDK Samsung officiel embarqué et classes DEX vérifiées ; **aucune autorisation de signature Samsung démontrée**. Aucun certificat nouveau.

Banc cloud vérifié : `adb devices -l` vide, `/dev/kvm` absent ; émulateur, S21+, S25+ et fournisseurs réels **non exécutés**. Reprendre sur le clone isolé D-20 et GLM_API34 réellement disponibles, puis S21+ seulement si accessible.

Pour reconstruire sur ce banc : checkout du commit ci-dessus, AAR officiel 1.1.0 vérifié (501608octets/SHA256f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654 ; blobcanoniquecc5663cca21cae8b2acf1f0558b98d3bb574bbb8), `:app-ui:assembleDebug --dependency-verification=strict -PrequireSamsungSdk=true -PsamsungSdkAar=<chemin-autorisé>`. Utiliser seulement le certificat Debug existant du banc, jamais créer une clé pour contourner Samsung ; relever l'empreinte de **cet APK local**, différente de celle du cloud s'il est resigné avec sa clé existante. Ne pas écraser une installation personnelle en cas de certificat incompatible.

| Scénario interne unique | Preuve attendue, ou réserve explicite |
| --- | --- |
| Mistral seul, puis Claude seul | Clé **de test autorisée**, saisie dans l'app seulement ; identité effective, HTTP/statut/motif exact, dépense et absence de second fournisseur/repli caché. Si aucune clé de test n'est disponible, noter NON EXÉCUTÉ. Aucune clé, requête privée ou donnée Santé dans les traces. |
| Téléphone seul / Auto | Statut AICore réellement mesuré, pas déduit du S21+. Si AVAILABLE : Nano prioritaire, aucun Gemma automatique ; sinon moteur seul et motif. Pas de téléchargement implicite. |
| Question → réponse → « détaille » / « continue » / « et ensuite ? » | Même sujet réellement poursuivi, texte/streaming présents, pas de catalogue JSON ; distinguer appel API réel et fixture. |
| Restauration sportive v1 >50 Mio | Réutiliser le générateur synthétique de LargeSportBackupRestoreTest, pas une sauvegarde personnelle. Import/confirmation, même historique et tombe après réouverture, absence de doublon ; interruption/échec sans écriture partielle. Jamais de profil personnel. |
| MapLibre | Protocole borné dans RECETTE-S25-CW029-PACKAGING : première carte utilisable, premières tuiles réelles, pan/zoom, retour. Chronos et appareil/API exacts ; compilation/Robolectric ne mesurent pas GPU/réseau. |
| Gemma après arrêt de processus | Secondaire, pas un chantier massif : fermeture/réouverture et génération brute seulement après traitement des points précédents ; ne pas inventer une réutilisation native de conversation. |

Retour attendu : SHA/APK/AVD-API ou appareil + ligne exécutée + réussite/premier défaut observable. Conserver les réserves Nano/Samsung/fournisseur réel séparées. Les 102 tests ciblés hôtes sont acquis ; aucune nouvelle suite générale ni APK propriétaire pour cette réception technique. Main et #277 restent inchangés.
