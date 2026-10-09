# Host Android Explorer / Anatomy — proposition Work

**Arbitrage reçu à Claude e867ff2 : hôte REJETÉ / SUPERSEDED comme écran.** Saver/worker adoptés,
runtime adapté, bridge accessible/selection policy/viewport remplacés par ses propres primitives.
[Suivi Work](../PLATFORM-2027-AUTONOMOUS.md#avancée-claude-à-la-dernière-vérification).
Ce contrat conserve la préparation historique ; aucune intégration du candidat ne doit être imposée.

**PRÉPARATION PLATEFORME — NON NORMATIVE.** Base Work `57467b9`, contrat/sources Claude exacts
`125f1e0c970a0e7105e26ba723cdece47fa11ed1`. Aucun arbitrage d’adoption par Claude.

Toute préparation Work destinée à Claude est candidate et non normative jusqu’à adoption explicite
par Claude. Claude peut l’utiliser, la modifier ou la rejeter sans considération du coût déjà engagé.
Cette règle vaut aussi pour les préparations précédentes Editorial/Today/replay et leurs tests.

## Frontière disponible

`ClaudeExplorerEntry(requestIdentity, load, content)` charge sur Default, rend Pending/Ready/Failed
au slot produit ; aucun exercice, guide, tempo, navigation, état démo ni accès Santé choisi.
Le loader reçoit les classes existantes Claude et une politique de sélection pure du caller ; le candidat catalogue prend exactement la taxonomie/catalogue ayant construit cet Explorer. Son identité opaque doit inclure tous ses inputs ;
la clé SavedState vérifie ensuite indépendamment exercice + guide sérialisé exact + timeline effective.
`prepareClaudeExplorerHost` prépare bounds/key et réchauffe le cadre paresseux du reducer sur worker.

`ClaudeExplorerHost` accueille les assets préparés, thème clair/sombre, styles de texte/badge et
modifiers du caller, effets live et slots d’indisponibilité/détail/contrôles. L’aspect du cadre vient
du viewBox Claude, pas d’un choix Work de deux formats. Le rendu par défaut est un **candidat**
remplaçable ; aucune navigation/fiche/convention typographique produit n’est imposée.
GuideScene, DrawOps et Path/Paint Android sont préparés sur Default. La publication des résultats
est explicitement sur Main.immediate, y compris avec l’intercepteur de continuation du banc Compose ;
loader/génération restent workers. Les labels conservent leurs textes et leurs styles BADGE/FAULT ;
positions finies vérifiées. Mesure de police/layout Compose
sur main, à distinguer de la génération de scène. Un texte trop large, hors cadre ou en conflit
n’est pas ellipsisé : texte intégral dans le flux repli, ordre stable, avec titre du repère pour
les numéros. Le flux complet fournit aussi l’équivalent TalkBack des textes dessinés.
Le host ne redimensionne ni n’invente les badges, os, postures, prescriptions ou consignes.

Transform unique DrawOps/labels/inverse gestes. Le cadre fitted des pastilles et le centre de référence du reducer peuvent différer : compensation de pan dérivée, fit inchangé à zoom ×1 et même point sous les doigts. Hit-test dans l’ordre Claude : repère, articulation,
muscle. Frame liée à l’instance exacte du guide et à l’état ; aucune zone stale admise. Un batch
pinch+pan est vérifié une fois et utilise le même viewport initial. Au zoom ×1, un drag vertical
simple reste au scroll parent Android ; touch slop système conservé. Aucune physique custom.

## SavedState et cycle de vie

Format v1 conservé. Decode borné, validation de clé/version/enums/valeurs finies, pause, scrub
relâché, bounds préchargés. **Aucun appel scene dans Saver.restore.** La visibilité d’une sélection
muscle/repère/articulation est résolue sur worker contre la scène exacte, avant d’autoriser gestes ;
une sélection devenue invisible est supprimée sans annonce/haptique. La correction est appliquée
seulement si l’état demandé est encore courant, jamais au guide suivant.

STOP pause ; RESUMED n’active pas Play. Nouvelle baseline, première frame delta nul. Effets live
seulement, aucune file sérialisée/rejouée. Reduced motion système observée ; phases/scrub/couches
et sélection restent disponibles, lecture automatique refusée conformément à Claude.
État temporaire SavedState, aucune nouvelle persistance utilisateur et aucun changement de DB.

## Accessibilité : contrat encore ouvert

**CANDIDAT — NON INTÉGRÉ** : bridge `accessibleSelect` temporaire, déjà préparé dans le lot précédent.
Il n’est pas un changement du reducer. Alternative proposée à Claude : événement pur
`SelectTarget(target: TouchTarget?)`, sans coordonnées ni dépendance Android. Le reducer serait
propriétaire de la validation existence/visibilité/rôle, et des mêmes effets live que Tap.
Une restauration silencieuse resterait une validation d’état, jamais cet événement interactif.
Claude peut choisir un autre modèle ou supprimer cette proposition. Le prédicat neutre de sélection évite de déduire la visibilité des seules raw touch zones : à ce snapshot, elles peuvent encore porter des muscles non peints ; le Tap pur filtre en plus couche et rôle. `ClaudeCatalogSelectionPolicy` ne fait que relayer ces mêmes faits publics, sans modifier le reducer ni les DrawOps.

Le host candidat expose SetProgress, Play/Pause, étapes précédente/suivante, phases nommées,
couches, principal/secondaire/stabilisateur, repères/articulations/muscles et zoom/pan sans gestes.
Rôles et nom de sélection explicités en texte : aucune dépendance exclusive à la couleur.
Groupe de traversal : figure puis labels dans l’ordre du moteur, puis légende et contenu du caller.
Ordre de focus/grands textes éprouvables localement ; TalkBack parlé/focus physique restent Galaxy.

## Futur graphe — décision produit ouverte

Pas d’intégration dans settings/app-ui produit. Profil temporaire : `anatomy-v2` → `domain-model` ;
`exercise-visual-2027` → `anatomy-v2`, ressources guides ; dépendance `content` au runtime nécessaire
à AnatomyV2.default (déjà dans Work). Host et renderer nécessitent Compose UI/foundation/material3,
lifecycle-runtime-compose et coroutines déjà présents. Le profil Today existant ajoute aussi
editorial/experience, uniquement au banc ; ce n’est pas une exigence de l’Explorer autonome.
Aucun asset embarqué supplémentaire, permission, secret, SDK Samsung ou clé de signature.

`ExerciseDetails.kt` / anciens croquis : exercice et prescription demeurent leurs faits ; loader
candidat peut recevoir le tempo réellement résolu, mais aucun remplacement automatique.
`BodyMap.kt` : BodyLocation/Pain et politique Santé existants restent propriétaires de leurs données.
Sélection pédagogique ne devient jamais un signalement de douleur ni une correction Santé.
NativeDrawOps et paquets Explorer sont des frontières préparées : revoir les noms/source sets et
l’ownership au moment d’une adoption, pas ajouter un second point d’entrée produit maintenant.
Claude arbitre ses slots, sa navigation, sa typographie et ses contrôles avant convergence.
