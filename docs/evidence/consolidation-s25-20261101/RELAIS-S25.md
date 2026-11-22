# Relais unique — campagne matérielle courte

Source Debug compilée : `6a58a9bbe6930e1d7999b3484898e9626a0aa332`, branche `codex/consolidation-s25-20261101`.
APK préparé : `app-ui-debug.apk`, 213536754 octets.
SHA-256 : `d44f8e31a7147137c891c097d4f256c75d2fc5c7ddc5939b3d1c23c2397d4953`.
Identité : `com.programmesport.adaptive.debug`, v0.48.0 (58), Android 14/API 34 minimum, ARM64 présent. Signature Debug v2 vérifiée, même certificat que le Debug cloud figé `3f56bf4c`. Ni Release ni nouvelle clé.

1. Codex Test : récupérer cet APK, contrôler son empreinte et l'installer sur le **profil jetable D-20**. Exemple : `adb -s SERIAL install --user ID_TEST -r app-ui-debug.apk`. Ne pas ouvrir ni extraire le journal du profil personnel.
2. Ouvrir `com.programmesport.adaptive.debug/com.programmesport.adaptive.MainActivity` sur ce profil. Aucun téléphone n'a été connecté à cette session cloud : l'installation physique reste à constater.
3. Si une installation Debug existante a une autre signature, ne supprimer aucune installation personnelle. Recompiler **le même commit** avec la clé Debug existante du banc (`:app-ui:assembleDebug --dependency-verification=strict`), puis relever l'empreinte de cet APK local distinct. Ne créer aucune nouvelle clé et ne signer aucune Preview/Release.
4. Paramètres → Assistant → **Vérifier la disponibilité**. Si « téléchargement requis », Wi-Fi validé puis **Préparer Gemini Nano**. Noter progression, résultat et éventuel refus ; un S25+ n'est jamais présumé compatible. Si Nano reste indisponible, conserver ce résultat et vérifier le moteur seul ; ne télécharger aucun autre modèle de substitution.
5. Exécuter une seule fois [CAMPAGNE-IA-COURTE](../../CAMPAGNE-IA-COURTE.md). Les clés personnelles se saisissent uniquement dans l'app. La ligne 2 peut honnêtement proposer moins de 45 min sans expositions démontrées : noter demande/proposition et cause, jamais considérer le budget comme une preuve de capacité.
6. Pour Nano disponible : noter également le modèle réellement affiché dans « Voir pourquoi », le premier fragment/délai, la continuité d'un second tour, puis arrêt/reprise. Le contexte est borné par `countTokens()` et `getTokenLimit()` ; un préambule/question trop long est refusé sans troncature. Aucun résultat natif Nano n'est encore acquis.
7. Renvoyer le tableau des dix essais : OK/pas OK, phrase et réponse utiles, temps du premier fragment, modèle, température ressentie et première erreur. Données et captures synthétiques dans le relais technique ; aucune clé ni journal personnel transmis.

Réserves ouvertes : disponibilité AICore réelle, téléchargement effectif et arrêt sur changement de réseau, génération/latence/contexte/arrêt Nano sur S25+, réseau réel des deux fournisseurs, température et tenue sur appareil. Les preuves JVM/Robolectric et la signature APK ne remplacent pas ces observations.
Le Debug antérieur `3f56bf4c` est conservé ; pas de remplacement rétroactif ni de nouvelle série de micro-bêtas. Aucun résultat Galaxy déclaré avant exécution réelle.
