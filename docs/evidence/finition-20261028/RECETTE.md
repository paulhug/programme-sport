# Finition Android 28/10/2026 — preuves, recette et réception

Branche `copilot/experience-finition-20261028`, issue de la convergence #209 `codex/integration-experience-190-20261027` @ `93b2371d`. Elle contient #218 (C-15/C-16/C-17), reporté sans conflit sur cette base, puis la finition décrite ici. Aucune permission, clé, signature ni modification de `main`.

## 1. Ce qui est livré

| Lot | Surface | Source unique (aucun second calcul) |
| --- | --- | --- |
| #218 qualifié | Widget 2 tailles, notification de séance, partage image de chapitre | `Glance.snapshot` / `Glance.live`, `Chapters.shareFr` |
| Anomalie #218 corrigée | Activer ou couper le verrou de l'application redessine aussitôt les widgets et la notification affichée (avant : seulement au prochain changement du journal) | `HomeWidgets.privacyChanged`, `AndroidSessionRuntime.privacyChanged` |
| A — Orbe-humeur | Braise : séance proposée **ou prévue** aujourd'hui. Sarcelle (orbe et halo de l'univers Corps, croissant) : jour de repos. Losange ambre à pulsation ample : décision. Anneau de reprise : séance en cours (prioritaire). Halo bas : calme | `OrbIntents.of(…, world)`, `Tomorrow.restDay` |
| B — Séance de demain | À partir de 17 h, carte « Demain » dans le brief (heure, exercices, matériel, réserves, « non engagée ») ; le toucher de l'orbe l'ouvre. Repos : « Jour de repos : rien au planning aujourd'hui. », sans incitation | `Tomorrow.preview` sur `SelfWorld.future` / `plans` |
| C — Mur des records | Chapitres › Records : chiffre Barlow 88 dp, unité à côté, date, valeur battue, source, historique depuis la première référence, signature de séance, actions TalkBack | `RecordsWall.scene` |
| D — Ciel du moment | Lueur de Jour : aube (aurore), jour (bleu-vert de l'aurore), crépuscule (braise d'Entraîner + violet de l'aurore), nuit (aurore sombre, 75 %). Un réveil par changement de moment, figé sans transition en mouvement réduit | `SkyMoment`, `AmbientBackdrop` |
| E — Corps à travers le temps | Corps › « À travers le temps » : mois par mois ou année par année, tuiles avec barre de séries, périodes vides en pointillé, Avant/Lire-Pause/Après, la fenêtre choisie pilote la figure, les régions et « Voir dans le Fil ». « Montrer cette période » : image hachurée, couche Sollicitation seulement | `BodyVoyage.periods` → `DigitalBody.scene`, `BodyVoyage.shareFr` |
| Accessibilité | 200 % : la période et les gestes du Corps ne s'écrasent plus (défaut aussi présent sur la rangée « Avant/Après » existante, corrigé) ; tuiles de mois sans troncature ; cibles 48 dp ; actions personnalisées sur chaque record | — |

### Règles de vérité retenues

- **Records** : la première valeur est une référence, jamais un record. Les charges sont comparées par exercice **et** façon de charger (barre, paire par main, machine, poids du corps lesté…). Tare inconnue, matériel inconnu et élastiques sont exclus, car leur charge ne se compare pas. Les tests sont comparés par protocole respecté, dans leur sens (plus bas est mieux si le protocole le dit). Les distances sont comparées par famille.
- **Repos** : le planning connaît une séance dans les 14 jours, mais aucune aujourd'hui. Un journal sans planning reste « calme », pas « repos ».
- **Demain** : seulement une intention prévue ou proposée. Sans plan connu, la carte le dit (« Le planning ne détaille pas encore son contenu »). Une douleur active est signalée comme réserve.
- **Image d'une période** : uniquement la sollicitation estimée, le nombre de séries et au plus trois régions. Jamais de douleurs, de santé, de charges ni de notes. Une période vide ne se partage pas.

## 2. Tests ajoutés

- `ExperienceFinitionTest` (JVM, 7) : règles des records, voyage et même fenêtre moteur, demain le soir seulement, humeurs, ciel ;
- `OrbMoodComposeTest` (Robolectric, 3) : orbe repos/braise dans le vrai dock, carte Demain et son action ;
- `ChaptersJourneyTest.recordsAndVoyage*` (application réelle, clair/sombre/200 %) : mur, historique, signature → bilan → retour, voyage mois/année, lecture/pause, image de période sans douleur ni charge, annulation ;
- `HomeWidgetTest` (+1) : séance close supprimée retirée de la semaine ; verrou basculé → rendu neutre puis retour, sans écriture au journal ;
- `ActiveSessionAndroidTest` (enrichi) : verrou activé pendant la séance → la notification affichée ne nomme plus l'exercice.

Les chiffres de la campagne complète figurent dans la description de la PR.

**Captures** : `docs/contracts/previews/finition-20261028/`. Ce sont des captures **synthétiques Robolectric** (360 dp), pas des affichages physiques. Les charges des données de test sont arbitraires : « Marche facile » peut y porter des kilos.

## 3. Recette native pour Codex (non exécutée ici)

L'hôte n'a ni accès KVM (`/dev/kvm` réservé au groupe `kvm`) ni ADB : aucun émulateur ni Galaxy n'a été exécuté. La recette est préparée sur le banc existant :

```sh
./gradlew :app-ui:assembleDebug :app-ui:assembleDebugAndroidTest
python tools/native-durability/ui_platform.py --serial <émulateur ou S21+> --disposable-install \
  --classes com.programmesport.adaptive.NativeOutsideAppTest --output /tmp/native-outside --force-stop
```

`NativeOutsideAppTest` utilise les vrais `AppWidgetManager`/`AppWidgetHost`, `NotificationManager`, `FileProvider` et service de séance. Le banc exécute `cmd appwidget grantbind` pour le **seul** paquet de fixture jetable, afin que l'hôte de test attache les widgets de l'application. Ce n'est pas une permission du manifeste.

1. Widgets : semaine vide sans invention, séance en cours → série (« 1 série sur M »), douleur absente, séance close puis supprimée retirée de la semaine, verrou → invitation neutre.
2. Notification : 0 → 1 série, pause, reprise, intention d'ouverture immuable, retrait à la clôture.
3. Partage : URI `….partage` en `image/png`, lecture par l'URI, fournisseur non exporté, effacement à l'annulation.

### Parcours physique S21+ (à la main, avec TalkBack et à 200 %)

1. Écran d'accueil → ajouter le petit et le grand Coup d'œil (depuis l'application : Chapitres › Coup d'œil › « Ajouter… »). Vérifier les polices Barlow/Space Grotesk dans le lanceur Samsung.
2. Démarrer une séance → valider une série : le widget et la notification passent à « 1 série sur M ». Toucher le widget → la séance. Pause depuis la notification → reprise à l'écran.
3. Terminer : la notification disparaît, le widget revient à la semaine. Activer le verrou de l'application : widget neutre aussitôt, notification sans exercice.
4. Chapitres › un mois › « Montrer ce chapitre » → aperçu → « Partager l'image » → annuler (rien ne part), puis partager vers une messagerie. Retour : la page Chapitres.
5. Chapitres › Records : TalkBack lit chaque ligne en entier ; actions « Ouvrir la source », « Ouvrir le bilan », « Voir l'historique ».
6. Corps › À travers le temps : mois, Lire puis Pause, Avant/Après, une période vide, « Montrer cette période » puis Annuler. En mouvement réduit, aucune animation de défilement.
7. Le soir après 17 h, la veille d'une séance au planning : l'orbe en sarcelle (si rien aujourd'hui) avec « Voir la séance de demain » ; la carte Demain dans le brief.
8. Mesurer l'orbe et le fond animé au repos (gfxinfo, CPU < 2 %) : le ciel n'ajoute qu'un réveil par moment de la journée.

## 4. Intégration

Le seul commit de #218 est reporté sans conflit sur `93b2371d`. Si #218 est reçu séparément, ne prendre ici que le commit de finition. Fichiers touchés par la finition :

- moteur pur : `experience-2027/.../chapters/RecordsWall.kt`, `body/BodyVoyage.kt`, `copilot/Tomorrow.kt`, `today/SkyMoment.kt`, `copilot/MorningBrief.kt` (humeur `REST`, `OrbIntents.of(…, world)`) ;
- interface : `Shell2027.kt` (orbe, ciel), `Brief2027.kt` (Demain, repos), `Chapters2027.kt` (Records), `DigitalBody2027.kt` (voyage, partage, 200 %), `MainActivity.kt` (intention de l'orbe), `ChapterShareImage.kt` (préfixe `corps`, rendu de période), `HomeWidget2027.kt`/`AndroidSessionRuntime.kt`/`AppLock.kt` (verrou) ;
- banc : `app-ui/src/androidTest/.../NativeOutsideAppTest.kt`, `tools/native-durability/ui_platform.py` (grantbind conditionnel).

## 5. Questions esthétiques pour Claude (vendredi)

1. **Orbe en braise pour une séance proposée** : le halo or de P2 devient braise, selon la bible §8.2. L'anneau intérieur reste or : faut-il le garder ?
2. **Repos** : orbe au dégradé de l'univers Corps et croissant blanc. Convient-il, ou faut-il garder le dégradé braise avec seulement un halo sarcelle ?
3. **Décision** : pulsation plus ample du halo ambre (0,78 → 1 au lieu de 0,92 → 1). Est-ce assez lisible, ou trop insistant ?
4. **Ciel du moment** : le crépuscule emprunte la braise d'Entraîner. Faut-il une teinte plus douce pour Jour ?
5. **Mur des records** : chiffre de 88 dp fixe (ne grandit pas avec le texte, pour ne jamais déborder) et marches d'or sous la valeur. Quand l'historique compte des dizaines d'améliorations, les marches deviennent très fines : faut-il les plafonner aux 12 dernières ?
6. **Voyage du Corps** : barre de séries en or, période active en braise, vide en pointillé, lecture à 1,6 s par période. Faut-il un fondu entre deux figures (désactivé en mouvement réduit) ?
7. **Image de période** : fond de l'instrument, figure hachurée, texte Space Grotesk. Faut-il y ajouter la signature d'une séance du mois ?
8. **Carte de partage de chapitre** (#218) : sans rangée de signatures, puisque le texte partageable n'en contient pas.
