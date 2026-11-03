# D20 — contrat CloudBudget sur Android AtomicFile

**Préparé et typé, non exécuté sur appareil.** Un seul scénario, un seul fichier AndroidTest neuf ; aucune policy générale, permission, composante de manifeste, dépendance, clé d'app, migration ou runner ajouté.

- Réutiliser d'abord le précontrôle installé complet de `D20-CAMPAIGN-COMMANDS.md` §1 et `D20-CONTROLLED-UPGRADE.md` : source publiée incluant le correctif de store et ce test, deux APK réellement installés et leurs empreintes, signatures, packages D20, UID, user et marqueur exacts. Aucun pin final n'est inventé ici.
- Classe fermée : `com.programmesport.adaptive.NativeCloudBudgetDeviceTest`.
- Méthode fermée : `syntheticAtomicBudgetCasReservationsCapReopenAndTamperAreFailClosed`.
- Opt-in exact : `nativeD20CloudBudgetFixture=synthetic-cas-reserve-cap-reopen-tamper-v1`. Une sélection de classe entière, une liste ou une autre valeur est refusée avant création de la fixture.
- Le test appelle le garde existant `requireNativeD20Fixture()` : identité réelle app/test, source compilée et installée, signatures, UID, marqueur et les deux opt-ins D20. Aucun fallback Debug, création de marqueur ou réparation.
- La clé AES logicielle injectée contient les octets publics `00..1f`. Seul un nouveau sous-dossier `SYNTHETIC-native-cloud-budget-*` reçoit les fichiers `SYNTHETIC-cloud-budget-v1`, `.new` et `.bak`. Ni budget d'app, alias AndroidKeyStore, préférence, repository ou fournisseur n'est appelé par la fixture.
- Contrat positif : CAS frais immédiatement lisible par la seconde instance, CAS périmé sans réécriture, plafond 5 millions, réservation de 4 millions, refus de 2 millions, réservation du million restant, refus d'un micro supplémentaire et relecture exacte par une instance neuve. Montants et horloge sont publics et synthétiques, sans transport.
- Contrat négatif : dernier octet du tag chiffré altéré ; lecture existante, relecture neuve et nouvelle réservation refusées par la cryptographie, sans réparation ou réinitialisation silencieuse du fichier.
- Le refus d'admission précède le bloc de création/cleanup. Aucun `@After`. Après admission, seuls les trois noms AtomicFile connus et leur racine fraîche sont supprimés ; jamais de suppression récursive d'un dossier d'application.

Après le précontrôle D20 et avec ses variables existantes, reprendre le même **AndroidJUnitRunner**, sans listener optionnel pour cette invocation :

```powershell
$CloudCase = 'com.programmesport.adaptive.NativeCloudBudgetDeviceTest#syntheticAtomicBudgetCasReservationsCapReopenAndTamperAreFailClosed'
& $Adb @Device shell am instrument -w -r @D20 -e class $CloudCase -e nativeD20CloudBudgetFixture 'synthetic-cas-reserve-cap-reopen-tamper-v1' $Runner
```

Ne pas ajouter `-e listener NativePlatformEvidence` : ce listener écrit sa progression avant le corps du test et ne vérifie pas cet opt-in spécifique. Il reste inchangé. La sortie instrumentation standard doit donner **un cas passé**, aucun ignoré ni échec ; le `sendStatus` final fixe confirme la suppression des seuls fichiers synthétiques, sans produire de fichier de reçu dans l'app.

Le typage acquis utilise les vrais exports Gradle/AGP corrigés `fa36527b`, le vrai BuildConfig AndroidTest généré et le store corrigé isolé d'Outdoor SHA-256 `2f8f32040fe180f1d455de8d936f4ab67cfa168d60541d11354cda90d544be19`. **Zéro test natif exécuté**, aucun ADB/Gradle lancé par ce lot. L'exécution appareil doit utiliser la candidate publiée, pas une combinaison d'APK ou de sources.

Cette preuve attendue concerne uniquement le backend Android AtomicFile, CAS et contrat du registre chiffré. Elle ne qualifie ni Keystore matériel, ni mort de processus, ni facturation fournisseur. Un refus NTFS correctement détecté ne remplace pas le succès fonctionnel Android attendu.
