# Réception finale Claude — Bêta Révélation 2027

Candidate : `5ed4e0fc548c53828cfb251c7bbf325978e98710`, branche `codex/studio-coach-20261020`, PR #146. Autorisation et convergence : [#148](https://github.com/paulhug/programme-sport/issues/148), [répartition R1–R4](https://github.com/paulhug/programme-sport/pull/146#issuecomment-6383794652), [relais opérationnel](https://github.com/paulhug/programme-sport/issues/148#issuecomment-6383998486).

## Corrections reçues dans une seule convergence

| Écart de la revue Claude | Code exécuté par l'application |
|---|---|
| R1 — commande Outdoor illisible en sombre | `OutdoorMap2027.kt` : surface opaque `surface`, texte `onSurface` et ombre pour l'action secondaire. Géométrie, ordre, libellés et gestes conservés. Les autres commandes ont déjà leur surface. |
| R2 — navigation 200 % sur deux rangées | `SignatureV2.kt` : cinq destinations sur une rangée de 64 dp, cibles de 56 dp, seuls les libellés plafonnés à 130 %, noms complets TalkBack. Insets système extérieurs ; Scaffold réserve la hauteur réelle. Aucun plafonnement du texte des pages. |
| R3 — deux boutons pleins dans Entraînement | `TrainingHome2027.kt` : bouton tonal et crayon exacts de Claude. |
| R4 — mot « aucun » affiché comme un chiffre | `ProgressUniverse.kt` fournit le nombre réel de jours ; `Progress2027.kt` affiche une phrase à zéro, une mesure au-delà. |

R3/R4 : trois fichiers de production et le contrôle Progrès repris par leurs **quatre blobs exacts** de Claude `98781ac69cb9b540037968f5c8e2cb27a6290ad2`. Leurs bases `d6d24ca8` étaient identiques à la candidate. Aucun historique ni HANDOFF Claude fusionné. [Intention et critères Claude](https://github.com/paulhug/programme-sport/blob/98781ac69cb9b540037968f5c8e2cb27a6290ad2/docs/contracts/EXPERIENCE-2027-REVUE-FINALE.md).

## Preuves et périmètre de la revue

[25 captures Android de l'application complète avant corrections](https://github.com/paulhug/programme-sport/actions/runs/40090366600/artifacts/12559735225), source `9adf4af`, archive SHA256 `a95f5b3c973bf7084e811f2598b7db6feaefd4b2c84a0eb7386f869e513856d5` vérifiée ainsi que chaque PNG. Vraie `MainActivity` installée, navigation et composants de production, aucun `setContent` de substitution. Certaines images Santé et figures montrent encore leur préparation asynchrone : elles ne prouvent pas une lecture terminée ni une figure dessinée. Elles ne qualifient pas R1–R4 et ne remplacent pas le verdict final.

Source convergée `5ed4e0f` : [21 contrôles hôtes ciblés réussis](https://github.com/paulhug/programme-sport/actions/runs/40092425823) (NavigationLabels1, OutdoorFreeRecorded2, ProgressJourney5, TrainingJourney9, ProgressUniverse4 ; aucun échec/erreur/ignoré). Archive [12559364021](https://github.com/paulhug/programme-sport/actions/runs/40092425823/artifacts/12559364021), SHA256 `22928d4340f4a792d26ac083b0f94ae4fdd702f9704569bb8679f590dcfac4d2`, XML et source vérifiés.

[Parcours Android natif ciblé réussi et sept captures à examiner](https://github.com/paulhug/programme-sport/actions/runs/40092425884/artifacts/12559303818). Archive SHA256 `ae7c7884aa162ebc8cf7b437b241d0d6b771a824a96207e58e44b7b2a1ffbeed`, chaque PNG et source/workflow/événement vérifiés. APK debug effectivement installé SHA256 `81fcd0061c2b647493b8c2a1cee4605764837a0db73f299f596f2198886d5283`, SDK officiel présent, jamais publié dans l'artefact. Aucun audit complet d'historique revendiqué par ce ciblé.

| Image réelle dans `experience-captures/captures` | Point de réception |
|---|---|
| `30-training-hero-r3.png` | Un seul bouton plein, changement de séance tonal avec crayon. |
| `31-progress-empty-r4.png` | Phrase « Aucun jour actif sur cette période. », sans faux chiffre. |
| `33-navigation-360dp-200-r2.png` | Une activité/10 min/un jour actif, barre 200 % sur une rangée. |
| `34-progress-footer-200-r2.png` | Dernière entrée visible au-dessus de la barre. |
| `35-outdoor-light-r1.png`, `36-outdoor-dark-r1.png` | Commandes opaques avec leur surface, fond de carte désactivé. |

`32-progress-active-r4.png` est l'état de chargement après ajout : il ne prouve pas la donnée affichée ; celle-ci est visible dans `33`. Le parcours vérifie hauteur de barre ≤88 dp (surface réelle 64 dp), une rangée, texte non tronqué, descriptions accessibles, contraste calculé texte/surface opaque ≥4,5:1 et retour du chiffre avec donnée via le moteur. Ce n'est pas une mesure de contraste OLED ou une preuve sur IGN réel. Aucun rejeu général.

Installations debug jetables gardées par marqueur, données synthétiques annoncées, aucune base utilisateur. Le verrou de capture de leur fenêtre est temporairement levé par l'instrumentation puis restauré ; aucun réglage de confidentialité du produit modifié. APK installé et PNG hachés, SHA source exact dans le reçu. Ni poids Gemma ni inférence inventée ; pas de preuve physique Samsung, GPS, IGN ou GPU Galaxy. Le fond IGN réel et les observations OLED/terrain restent à recevoir sur Galaxy ; une surface opaque isole le contraste des commandes de la couleur du fond.

## SDK officiel et signature

Le SHA de blob **retrouvé par le propriétaire** `cc5663cca21cae8b2acf1f0558b98d3bb574bbb8` débloque le transport existant. Les deux runners de convergence l'ont récupéré et ont vérifié **501608 octets**, SHA256 `f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654` **avant compilation**. Aucun secret modifié. Le constat d'indisponibilité sur `9adf4af` reste historique, sans ce paramètre explicite ; il n'établit plus un blocage actuel.

Livraison par le seul workflow historique `.github/workflows/build-preview.yml`, sur la branche Codex, checkout/source/workflow au même SHA. Fournir `samsung_sdk_blob_sha=cc5663cca21cae8b2acf1f0558b98d3bb574bbb8`, `source_ref=<SHA final exact>`, `diagnostic=none`, `publish_release=false`. La signature requiert le vrai visa Claude et les contrôles existants du même run. Version 0.48.0/code58 ; package `com.programmesport.adaptive.preview` ; certificat SHA256 `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`. Aucun APK signé ou livré à ce stade. APK et reçus uniquement en artefact Actions privé après réception.

## État de la réception avant le visa final (historique)

La revue Claude `d6d24ca8`, complétée par son patch `98781ac`, porte sur l'ancienne source et décrit les quatre écarts. Elle ne vaut pas visa du nouveau SHA. Après examen des preuves ciblées : appréciation globale, seuls éventuels écarts critiques avec intention/critères, observations non bloquantes Galaxy et verdict explicite sur la source convergée. Aucun agent de substitution ni visa inventé ; `claude-review.json` reste **PENDING**. Le verdict authentique sera lié dans #148 ou #146 avant activation du reçu.

## Recette Galaxy de la Preview vérifiée

Installer comme mise à jour du même package, **sans désinstallation ni effacement**. Vérifier historique, séances et réglages conservés ; Aujourd'hui → séance → pause/arrière-plan/reprise → bilan ; Santé → années/mois/jours → détail/source et synchronisation consentie ; Assistant → discussion/reprise/état réel du modèle ; Outdoor → carte, GPS, document/photo/import/annulation et reprise. Vérifier voix audible, verrouillage, grand texte, TalkBack et sélecteur OEM. Regrouper les retours : Claude pour Experience, Codex pour technique, mixte ensemble. Observation propriétaire [non bloquante](https://github.com/paulhug/programme-sport/issues/148#issuecomment-6384192355) : trouver Outdoor sans aide puis y revenir depuis plusieurs univers ; observer la pertinence de la répartition des cinq destinations, sans présumer une solution ni modifier la candidate avant bêta.

Périmètre 2027 figé, 201 exercices et admissions inchangés. PHANTOM-02 et SEC-O2 ouverts avec leur portée. Corpus actuel conservé, citations après bêta et correction des retours. Aucun changement main/Samsung, clé, secret, permission sensible ou sauvegarde.


## Visa favorable réellement reçu et condition satisfaite

Le [verdict favorable Claude](https://github.com/paulhug/programme-sport/pull/146#issuecomment-6384351473), commit `ce2dadaa31de07de8509709b0f514f15e4b8313d`, remplace l'attente décrite ci-dessus. Le visa couvre `c6b9a253` plus exactement `Today2027.kt` (`ca06aa597a27949cf48806799dec44968d968c95`) et `Run52ProductShellTest.kt` (`874cce79394399bebf06e8b84a1f7846075ba484`). Ces deux blobs seuls sont reçus dans `733c0eb507aff00b165edb1a2a7e0db15001f4df`, comparaison distante vérifiée. Le reçu APPROVED porte sur cette correspondance exacte, pas sur une autre version. Aucun changement à R1–R4, navigation, illustrations, corpus, secret ou certificat.

La livraison complète est confiée directement à Codex. La chaîne Preview historique doit maintenant être lancée au SHA final exact, avec les paramètres autorisés ; ses contrôles propres restent obligatoires. Aucun APK signé ou run de livraison réussi n'est revendiqué avant preuve. Recette Galaxy et réserves précédentes conservées.
