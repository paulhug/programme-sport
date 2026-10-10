# Recette Galaxy — Experience 2027

Recette privée, pas une Release publique. Installer **uniquement l’APK finale** identifiée dans
[PRE-CANDIDATE-GALAXY-2027](PRE-CANDIDATE-GALAXY-2027.md) : SHA source, SHA-256 du binaire,
version/code et certificat Preview historique. Les résultats locaux ne ferment aucun test physique.

## Candidate finale — récupération

[Archive privée du run65](https://github.com/paulhug/programme-sport/actions/runs/38052466440/artifacts/11670349644) ; expiration **13 octobre 2026 à 13:14 UTC**.
Télécharger et extraire `Programme-Sport-0.46.0-Samsung-recette.apk` : c'est l'unique
APK finale de cette candidate. Version **0.46.0 / code56**, package
`com.programmesport.adaptive.preview`, source **eaa99df1581ff53c330272ed6ce73743764cc882**.
SHA-256 APK attendu, réellement calculé par CI :
`6b43b52d4cd62d9ebbd9e936db42f156d0bb3c964b67597f9a0ce20a40a707ea`.
Certificat Preview historique vérifié par le runner :
`df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`.

La chaîne CI complète est verte (2 496 cas, Lint, signature, identité, contenu et upload).
Le workspace de recette s'est déconnecté ; aucune extraction/relecture indépendante
locale ni nouvelle installation Galaxy n'est prétendue. La taille ZIP **58.14 Mio**
ne doit pas être confondue avec la taille APK. L'archive contient les neuf preuves
originales, dont `provenance.json`, `signature.txt` et `SHA256SUMS.txt`.
Comparer le checksum avant installation ; un écart impose d'arrêter et de le signaler.
Les sessions A–J ci-dessous sont le protocole physique préparé, pas des résultats déjà exécutés.

## Préparer et rapporter

Conserver l’installation Preview actuelle et ses données. Ne pas désinstaller, effacer le stockage,
changer la clé ou réinitialiser pour faciliter un test. Si Android refuse la mise à jour, arrêter :
noter le message exact, version/code installés et identité du package. La même versionCode peut être
réinstallée si le certificat et l’applicationId sont identiques ; une version installée plus récente
nécessite un arbitrage, jamais une désinstallation automatique.

Avant A : relever Diagnostics → version, SHA, certificat, modèle/API et SDK Samsung. Ces métadonnées
sont partageables. Pour chaque incident, noter **session/ID, préparation, actions exactes, attendu,
observé, heure locale, premier lancement ou retour, réseau, thème, police et mouvement**. Chronométrer
le temps action→première réponse et action→données utilisables séparément. Un écran inconnu/partiel
est un résultat distinct d’un zéro. Arrêter le scénario au premier problème reproductible.

Partager les diagnostics catégorisés ; masquer noms privés, Santé, texte Assistant, notes et
coordonnées sur toute image transmise. Aucun transcript, clé, token, export Santé ou GPX personnel
n’est nécessaire. Pour la confidentialité, employer une phrase synthétique distinctive.

Les sessions sont indépendantes, de 10 à 25 minutes. Faire A avant les suivantes, garder H différée
et J pour la fin. Ne pas marcher en regardant continuellement le téléphone ; manipuler à l’arrêt.

## A — installation / migration (10 min)

| ID / préparation | Actions | Attendu et observation | Diagnostic si échec |
| --- | --- | --- | --- |
| A1 — Preview historique installée | Installer l’APK finale comme mise à jour ; ouvrir une fois | Mise à jour acceptée, même identité/certificat ; aucun reset obligatoire, ni nouvelle base silencieuse | Message Android ; versions/codes ; certificat Diagnostics |
| A2 — données préexistantes | Vérifier préférences, programmes/objectifs, activité ancienne, fil Assistant, favori et historique Editorial | Données connues identiques ; phrase déjà engagée stable ; absence signalée, jamais donnée fabriquée | Domaine, nombre approximatif et action ; pas de contenu privé |
| A3 — Samsung/HC selon installation | Ouvrir Connexions, vérifier fournisseur et permissions, faire un import autorisé | Samsung SDK réel annoncé ; refus/révocation explicites ; provenance et dates de mesure/import distinctes | Version fournisseurs ; statut/compteurs import ; catégorie d’erreur |
| A4 — SEC-O4 | Fermer/revenir ; relancer après fermeture de l’app | Base chiffrée réutilisée, données conservées ; clé indisponible = refus explicite, pas reset | Erreur catégorisée, état du verrou, moment de la fermeture |

## B — Today / navigation générale (10–15 min)

| ID / préparation | Actions | Attendu et observation | Diagnostic si échec |
| --- | --- | --- | --- |
| B1 — journée connue | Today → séance → retour ; Today → Santé → activité → retour | Destination réelle ; contexte pertinent conservé ; aucune série validée par navigation | Chemin exact, destination et perte de contexte |
| B2 — P46-02/09/10 | Parcourir Today, Programmes, Progrès → fait source ; revenir | Scroll utilisable, actions identifiables, transitions fluides ; observer densité/hiérarchie/interactivité | Surface, geste, délai ; vidéo synthétique courte si utile |
| B3 — accessibilité | Refaire B1 en clair puis sombre ; police jusqu’à 200 % ; mouvement normal puis réduit | Texte, boutons et graphes lisibles ; information complète sans animation ; aucun contrôle masqué | Thème/police/mouvement ; nom du contrôle |

## C — Pédagogie (15 min)

Choisir pompe, développé couché ou squat guidé, mouvement haltères, machine, course/cardio et geste
technique marqué « À apprendre accompagné ». Il suffit de cet échantillon ; les 201 fiches ne
nécessitent pas une revue manuelle exhaustive.

| ID / préparation | Actions | Attendu et observation | Diagnostic si échec |
| --- | --- | --- | --- |
| C1 — CW-PEDAGOGY-001 | Explorer → fiche ; parcourir contenu essentiel ; ouvrir un des cinq guides | Bonne identité, français/Unicode, chargement et fallback accessibles ; une seule fiche | Nom/ID d’exercice, section, ouverture froide/chaude |
| C2 — guide complet | Pédagogie → phases → anatomie → erreurs/corrections → sécurité → variante → retour | Navigation et retour cohérents ; contrôle atteignable, visuel et texte compréhensibles | Section, phase/vue, action et retour |
| C3 — coached / WC-EXERCISE-C01 | Lire la fiche technique ; refaire à 200 %, TalkBack activé et thème sombre | Avertissement présent lorsqu’écrit ; absence ≠ « sûr seul » ; annotations/sections lisibles | ID exercice, taille, annonce réellement entendue |

## D — séance active (20 min)

Utiliser une séance courte adaptée à ses capacités ; la recette n’impose aucune charge ni effort.

| ID / préparation | Actions | Attendu et observation | Diagnostic si échec |
| --- | --- | --- | --- |
| D1 — CW-TRAINING-004 | Démarrer, lire prescription, régler une série, enregistrer un résultat volontaire | Charge/poids du corps/allure/tempo explicites quand prescrits ; résultat unique | Session et révision sans notes, commande et statut |
| D2 — P46-06 / cues | Repos → pause → reprendre ; laisser finir un timer sans confirmer de série | Durées humaines ; aucune validation automatique ; vibration seulement selon politique/réglage | Valeur affichée, comportement vibration/TalkBack réel |
| D3 — lifecycle | Rotation pendant réglage ; arrière-plan ; notification Ouvrir/Pause/Reprendre ; revenir | Séance et réalisé conservés ; ancienne action refusée si périmée ; aucune notification double | Révision, notification, app visible/cachée et durée |
| D4 — fin/abandon | Terminer ou abandonner explicitement, fermer/revenir | État durable, série non dupliquée, service/notification arrêté ; aucun timer relancé | Statut/session/runtime Diagnostics ; mode de sortie |

## E — Outdoor (20–25 min, priorité P46-01/02/03)

Préparer une route courte sans danger ; GPS seulement avec consentement. Ne pas conclure à la
praticabilité d’un tracé depuis sa seule géométrie.

| ID / préparation | Actions | Attendu et observation | Diagnostic si échec |
| --- | --- | --- | --- |
| E1 — P46-03 / WC-OUTDOOR-C04 | Créer route, ajouter 2 étapes, Modifier/Insérer/Retirer/Monter/Descendre, drag si disponible, inverser, undo, recalculer | IDs/ordre corrects ; ancien tracé invalidé immédiatement ; nouveau tracé cohérent, pas de réapparition ancienne | Ordre synthétique avant/après, action, état « recalcul » |
| E2 — P46-01 | Pinch deux doigts zoom in/out, pan, +/−, tap/long press | Zoom dans les deux sens ; parent ne vole pas le geste ; pinch n’ajoute pas de point | Intégré/plein écran, online/offline, doigts/geste et effet |
| E3 — P46-02 | Alterner carte, scroll vertical, profil/inspection et étapes | Pas de sélection accidentelle ; direction/nesting praticables ; aucun seuil arbitraire imposé par la recette | Surface et geste concurrent, capture synthétique courte |
| E4 — CW-OUTDOOR-003 | Lancer suivi → sortie plein écran → Voir le parcours → sortie → Retour système → sortie | Même caméra/zoom/route ; Voir/Retour gardent le suivi ; profil et position distincts ; GPS faible = état explicite | Nombre création/destruction MapView si disponible ; catégorie qualité GPS, pas de coordonnées |
| E5 — relief / safety | Inspecter un point et une zone à altitude/terrain incomplet | Relief manquant reste inconnu/« au moins » ; aucune altitude inventée ni promesse « sûr » | Portion concernée anonymisée, source/provenance, libellé |
| E6 — rotation/arrêt | Tourner le téléphone pendant suivi, revenir puis Arrêter | Retour cohérent ; Arrêter stoppe vraiment les callbacks ; aucune View/listener multiple | Mode avant/après, statut suivi et nombre MapView |

## F — offline (15 min)

| ID / préparation | Actions | Attendu et observation | Diagnostic si échec |
| --- | --- | --- | --- |
| F1 — paquet volontaire | Télécharger une zone couverte ; attendre prêt ; consulter taille/métadonnées | Prêt seulement après publication complète ; remplacement n’efface pas l’ancien avant succès | Statut, taille/counts, catégorie erreur |
| F2 — prêt confirmé | Couper réseau/mode avion ; ouvrir carte, profil, POI disponibles et route sauvegardée | Capacités promises disponibles sans raster caché nécessaire ; couverture/densité/absence explicites | Zone anonymisée, capacité, état réseau/package |
| F3 — interruption | Interrompre un remplacement, quitter/revenir ; supprimer le paquet volontaire puis rouvrir | Partiel jamais prêt ; ancien complet conservé tant que remplacement non prêt ; suppression durable | Published/partial/absent, taille/statut, moment interruption |

## G — Santé / archive réelle (20 min, P46-08)

| ID / préparation | Actions | Attendu et observation | Diagnostic si échec |
| --- | --- | --- | --- |
| G1 — archive personnelle intacte | Ouvrir Santé, 1 jour →7→28 jours ; changer date et filtres | Réponse non bloquante, pas de crash ; historique ancien disponible, limites explicites | Temps première réponse/données, période, volume approximatif |
| G2 — anciennes activités/sommeil/vélo | Ouvrir détail long, revenir, changer filtre, rouvrir | Liste sans logs fins, détail à la demande ; absence ≠ zéro, date mesure ≠ import | Domaine/période/compteurs ; aucune valeur privée exportée |
| G3 — corrections/exclusions/révisions | Sur un élément déjà identifié, consulter provenance et décisions ; retour/reopen | Totaux/révisions cohérents, exclusion respectée, aucun déplacement arbitraire de date | Type d’élément et décision ; durée, mémoire observée/crash |

P46-08 se ferme seulement avec observations satisfaisantes de cette archive réelle. Les fixtures
synthétiques et la vitesse de l’émulateur ne préjugent pas de ce résultat.

## H — Assistant (20 min, puis reprise différée)

| ID / préparation | Actions | Attendu et observation | Diagnostic si échec |
| --- | --- | --- | --- |
| H1 — modèle réellement chargé, P46-05 | Questions ordinaires : « Pourquoi la Révolution française a-t-elle eu lieu ? », « Explique un montage de cinéma », « Aide à écrire un courrier administratif fictif », « Différence RAM/stockage ? », « Idées pour un voyage à Lyon », « Recette simple avec des lentilles » ; reprendre un ancien sujet non sportif | Réponse sur le sujet, aucun détour spontané entraînement/Santé/programme ; pas d’action non demandée | ID modèle/backend et sujet ; jugement/erreur, pas transcript privé |
| H2 — P46-04 | Même fil long, paginer, revenir à la lecture ; cold start ; lendemain puis après absence réelle ≥48 h | Même fil/historique ; contexte daté, ancien fait pas présenté actuel ; lecture non arrachée par streaming | Date réelle et intervalle, ancrage/perte du fil, cold/warm |
| H3 — CW-ASSISTANT-006 | Santé locale OFF : question ordinaire puis question personnelle ; ON avec contexte choisi explicitement puis OFF pendant traitement | OFF n’envoie aucune valeur importée Santé ; ON contexte explicite et daté ; retrait/revocation cohérents | Consentement/contexte sélectionné, erreur catégorisée ; preuve modèle ne se déduit pas d’une réponse générique |
| H4 — CW-ASSISTANT-005 | Avec entrée synthétique, réponse en vol → effacer fil ; recommencer avec catégorie/reset seulement dans un profil de test volontaire ; ouvrir nouveau fil, attendre réponse tardive/retry | Aucun ancien tour ne ressuscite ; nouveau fil intact ; opération destructive du profil principal non exigée | Type purge, timing, génération/statut ; pas transcript |
| H5 — clipboard/lecture | Copier réponse synthétique ; streaming en cours → lire ancien passage → revenir récent | Aperçu sensible masqué selon OEM ; lecture conservée ; copie fidèle et explicite | Modèle/Android, aperçu observé et geste de navigation |

Le reset de données réelles n’est pas demandé. H4 catégorie/reset est facultatif, réservé à une
installation/profil explicitement jetable. SEC-O2 reste décision propriétaire : ne pas tester une
restauration ancienne dans le profil principal pour prétendre fermer la purge sans trace.

## I — confidentialité (10 min, P46-07 / SEC-O5)

Désactiver volontairement le verrou seulement pour distinguer la politique des surfaces ; utiliser
un marqueur synthétique et réactiver ensuite le réglage initial.

| ID / préparation | Actions | Attendu et observation | Diagnostic si échec |
| --- | --- | --- | --- |
| I1 — verrou OFF | Capture écran ordinaire, Santé, Today avec/sans signaux Santé, Assistant ordinaire puis contexte Santé | Ordinaire capturable ; Santé protégée ; pas de FLAG_SECURE global de facilité | Surface exacte, contenu sensible synthétique, message capture |
| I2 — propriétaire sensible | Dialogue Santé/diagnostic/mot de passe ; navigation/retour ; clavier ; rotation ; arrière-plan/récents | Dialogue/aperçu sensible protégé ; retour ordinaire libéré après dernier propriétaire ; pas de frame évidente exposée | Parcours, capture/recents, clavier, rotation et timing |
| I3 — verrou ON | Arrière-plan/revenir, cold start/process restart puis déverrouiller | Aucune restauration d’un état déverrouillé ; preuve obsolète refusée ; écran protégé selon réglage | État verrou, authentification refusée/réussie ; catégorie d’erreur |

La protection du texte libre Assistant est une classification limitée, pas une garantie universelle
de reconnaître toutes langues/paraphrases. Le verrou volontaire protège toutes les conversations.
Ne transmettre aucune capture de données réellement privées pour démontrer un défaut.

## J — lifecycle Samsung (15 min)

| ID / préparation | Actions | Attendu et observation | Diagnostic si échec |
| --- | --- | --- | --- |
| J1 — états engagés | Préparer séance pause/résultat, fil/contextes, route enregistrée et offline prêt ; retirer l’app des récents, relancer | Journal/résultats uniques, fil/contexte engagé et package repris ; brouillon temporaire peut disparaître ; GPS ne repart pas implicitement | Action OEM exacte, révisions/compteurs, notification avant/après |
| J2 — force-stop volontaire | Si praticable, arrêter depuis paramètres Android puis relancer | Nouvelle ouverture depuis vérité durable ; aucun service zombie ; redémarrage automatique non promis après force-stop | Méthode exacte, heure, PID si instrumentation disponible |
| J3 — mort système réellement observée | Plus tard, relancer après qu’Android a effectivement tué le processus | Aucun résultat dupliqué ; SessionClockIssue si origine perdue ; jamais minuteur reconstruit depuis heure civile | Indice réel du kill ; sinon noter « mort OS non prouvée » |
| J4 — reboot facultatif sûr | Reboot normal, relancer séance non terminée | Origine monotone nouvelle = incertitude explicite ; données engagées présentes | Reboot distinct de kill/force-stop ; état d’horloge |

Retirer des récents, Activity recreation, kill, force-stop, reboot et LMK sont six preuves distinctes.
Ne pas forcer un LMK, remplir le stockage, couper brutalement l’alimentation ou supprimer un alias
Keystore du téléphone principal. ENOSPC/fsync/power-loss et invalidation OEM peuvent rester ouverts.
Keystore répondant ≠ TEE/StrongBox ; noter hardware-backed uniquement si une API/diagnostic réel
l’établit. Les diagnostics existants n’attestent pas cette propriété matérielle.

## Verdict

Pour chaque ID : **PASSÉ GALAXY**, **ÉCHEC REPRODUCTIBLE**, **NON EXÉCUTÉ**, **NON APPLICABLE**
ou **PREUVE INSUFFISANTE**, avec circonstances. P46-01/02/03/07/08 et P46-05 modèle réel se ferment
uniquement sur leur observation physique. P46-09/10 alimentent la prochaine passe Claude, sans
refonte Work de cette candidate. Le prochain lot part de ces résultats, pas d’une nouvelle simulation.
