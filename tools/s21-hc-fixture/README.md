# Outil fictif Health Connect — S21 SM-G996B uniquement
Java natif API34+, cinq WRITE (pas/distance/calories actives/FC/poids), aucun READ/INTERNET/delete ; gardes modèle Samsung, refus AVD et intention explicite.
Pilote PAR DÉFAUT : 53 pesées hebdomadaires, puis quatre jours récents d’intervalles 5min/FC à la minute ; arrêt strict après4661 enregistrements, lots≤500.
Extension uniquement avec extra booléen `fullYear=true` : reprend le MÊME jeu/end/checkpoint jusqu’à365jours/420533records, du plus récent au plus ancien ; mêmesclientIDs synthétiques/version1.
Lancement réservé au banc après revue/signature test EXISTANTE : `adb -s <S21> shell am start -n com.programmesport.s21hcfixture/.MainActivity -a com.programmesport.s21hcfixture.TEST_S21 --ez testS21 true` ; ajouter `--ez fullYear true` uniquement après GO distinct pour l’année.
Bouton autorisations : action publique `HealthConnectManager.ACTION_MANAGE_HEALTH_PERMISSIONS` + `Intent.EXTRA_PACKAGE_NAME` de CET OUTIL ; accorder uniquement ses cinq écritures OS, jamais modifier la production ; constantes vérifiées par javap.
Reprise idempotente après succès du lot ; passage en arrière-plan suspend après le lot en cours, jamais d’autoreprise ; quotas/codes fermés ; ancien checkpoint d’ordre1 déjà commencé refusé sans effacement.
Linux : `bash build-unsigned.sh` ; Windows : `./build-unsigned.ps1 -SdkPath '<SDK_EXISTANT>' -JdkPath '<JDK_EXISTANT>' -PlatformVersion 'android-37.0' -BuildToolsVersion '36.0.0'` ; chemins/versions Windows obligatoires, sorties APK NON SIGNÉES.
Scripts sans Gradle, clé, signature, réseau ni installation ; Root seul revoit/compile ; le banc réutilise sa clé de test existante ; ne pas effacer préférences/HC.
HC tiers → Samsung Health NON ATTESTÉ : observer d’abord le pilote ; aucune comparaison Samsung ni lecture totale des calories n’est garantie par ces injections.
