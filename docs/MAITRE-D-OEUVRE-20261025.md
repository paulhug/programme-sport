# Maître d'œuvre — décisions du propriétaire du 25 octobre 2026

Origine : débrief du propriétaire sur la bêta **0.48.0 / code 58 · recette 102 · source `df929cb`** (HEAD de `codex/studio-coach-20261020`). Cette branche (`claude/ux-refonte-20261025`) part exactement de cette source.

## 1. Organisation décidée par le propriétaire

- **Claude = n°1 (maître d'œuvre)** : expérience, ergonomie, esthétique, présentation, navigation, calibrage de l'Assistant. Pleins pouvoirs pour réorganiser l'Experience Layer, sur ses propres branches.
- **Codex = n°2** : moteurs, données, build/CI, intégration. **Il passe n°1 dès que Claude est indisponible** (limite de session ou de quota), et **Claude redevient n°1 à son retour**.
- **Grok** : moteur cartographique (tuiles, chargement, itinéraires), sur sa branche `grok/regional-map-android-20261023`.
- **Grokbot** : croquis d'exercices manquants, selon la règle du §4.

Aucun agent ne pilote les autres techniquement : la coordination passe par ce fichier, `docs/contracts/CLAUDE-WORK-RELAYS.md` et les HEAD réels des branches.

## 2. Décisions qui complètent ou remplacent PROJECT-LAWS (sur ces points seulement)

Le propriétaire demande explicitement, ce qui vaut décision nouvelle :
1. **Refonte complète de la partie Outdoor** (« inutilisable »).
2. **Suppression/archivage** d'une séance, d'un programme ou d'un plan non voulu ou non réalisé.
3. **Reprise des croquis d'exercices** non faits (voir §4), qui ne sont plus « hors périmètre ».
4. **Refonte UX/UI de l'ensemble** sauf l'onglet Accueil (« Aujourd'hui »), jugé bon.

Tout le reste de PROJECT-LAWS reste en vigueur : données et garanties sacrées, pas d'APK utilisateur / Release / Bêta Révélation sans accord explicite, aucune clé, signature, secret ni permission globale touchés, SEC-O2 réservé, aucun schéma ni format de sauvegarde modifié sans accord. Ces quatre décisions n'ouvrent pas N10+, Wear OS ni 2028.

## 3. Retours du propriétaire sur la 0.48.0 (à traiter dans cet ordre)

1. **Outdoor / carte** (priorité 1, à refaire) : la carte est enfouie dans un onglet puis un sous-onglet, non ergonomique ; tuiles trop lentes à charger ; impossible de créer un itinéraire en boucle ; OSM ne charge pas. → Claude (accès, parcours, écrans) + Grok (moteur de carte, tuiles, boucles).
2. **Santé** : impossible de savoir si les données sont chargées correctement ni si elles se chargeront seules ; au-delà de 10 mois il faut attendre plusieurs dizaines de minutes et réessayer plusieurs fois. → Claude (écran d'état : chargé / en cours / manquant / erreur, reprise visible), Codex (import et lecture pluriannuels, mesures avant/après).
3. **Assistant** : mêmes défauts qu'avant, réponses systématiquement trop longues (calibrage ou restriction ?), et il semble ne pas avoir accès à l'ensemble des données de l'application, ce qui est son rôle. → Claude (longueur, ton, cadrage des réponses), Codex (accès aux données via les voies autorisées par les lois de sécurité existantes).
4. **Suppression** de séance/programme/plan : toujours impossible. → Claude (parcours, confirmation, annulation), Codex (persistance sans destruction non confirmée ni migration non approuvée).
5. **Croquis** : tous ne sont pas faits (§4).
6. **UX générale** : à revoir. Seul « Aujourd'hui » est conservé comme référence.

## 4. Croquis d'exercices : règle impérative pour Grokbot

Référence unique = **les croquis déjà terminés par Claude** :
- les **postures rédigées** (139 au registre, chaîne d'admission L-CL-24→25→30→31→32→33 : `exercise-visual-2027/src/main/resources/illustration-admissions-lcl25..33.json`, `illustration-declarations-2027.json`, rendu via `SketchRig2027` / `ExerciseIllustration2027`) ;
- les **5 guides complets** (squat, développé couché, soulevé de terre, traction, pompe : `docs/contracts/previews/exercise-guide-*-{a,b}-light.png`).

**Interdit de prendre comme modèle** : les 21 anciennes planches (`CatalogueSketches.kt`, `MoreSketches.kt`, conversion automatique L-CL-17, retirée en L-CL-22 car genoux à l'envers, course = marche, vues de profil erronées) ni les exercices encore sans dessin (36 fiches de `unillustrated-exercises-2027.json`).

À produire : les dessins pour ces 36 fiches, dans le même style que les postures rédigées, avec les mêmes identifiants d'exercices et le même processus d'admission (revue, empreinte SHA-256, test de rendu). Aucun dessin ne doit être présenté comme relu professionnellement.

## 5. Passation quand Claude est absent

Codex devient n°1 et :
1. Vérifie le HEAD réel de `claude/ux-refonte-20261025` et lit ce fichier, `PROJECT-LAWS` puis `HANDOFF`.
2. Continue l'ordre du §3 sans rouvrir ce qui est reçu ; ne fusionne pas de branche Claude sans lecture sélective.
3. Ne prend aucune décision visuelle écran par écran qui contredit `docs/EXPERIENCE-2027.md` et `docs/VISUAL-DIRECTION-2027.md` ; en cas de doute, il garde l'écran existant.
4. Note chaque changement dans `docs/contracts/CLAUDE-WORK-RELAYS.md` pour que Claude puisse reprendre à son retour.

Au retour, Claude compare les nouveaux commits, conserve les modifications de Codex et reprend la main.

## 6. Limites connues

CI du 23 octobre en échec avant toute étape (cause inconnue) ; aucune compilation locale possible dans l'environnement de Claude ; aucun essai physique Galaxy. Les résultats hôte/émulateur ne prouvent ni le GPS, ni le rendu GPU, ni Gemma réel. Aucune validation de ces refontes n'est revendiquée tant qu'elles ne sont pas testées sur appareil par le propriétaire.

## 7. Décisions UX du maître d'œuvre (à exécuter par l'agent de build)

Modifiables seulement si le code l'exige ; dans ce cas, noter pourquoi dans `CLAUDE-WORK-RELAYS.md`.

1. **Carte** : destination de la barre du bas, accessible en 1 tap de partout (fini onglet puis sous-onglet). La barre garde 5 destinations sur une rangée : **Progrès devient une section en tête de Santé** (« Santé & Progrès »), sans perdre aucune fonction. Validé par le propriétaire le 25 octobre.
2. **Aujourd'hui** : inchangé, c'est la référence visuelle du propriétaire.
3. **Chargement de la carte** : afficher tout de suite un fond local ou le dernier état connu, puis les tuiles ; barre de progression ; si OSM est injoignable, message clair et bouton Réessayer. Jamais d'écran vide silencieux.
4. **Itinéraire en boucle** : un seul parcours guidé (départ, distance cible, génération, aperçu, enregistrement). Un échec de génération dit pourquoi.
5. **Santé** : écran d'état de synchro par période (chargé / en cours / manquant / erreur), dernière synchro, bouton Reprendre, indication que la synchro continue seule. Une plage de plus de 10 mois ne doit plus exiger plusieurs essais manuels.
6. **Séances, programmes, plans** : suppression ou archivage depuis la liste et le détail, avec confirmation et annulation. Aucune migration destructive ni changement de schéma sans accord du propriétaire.
7. **Assistant** : réponses courtes par défaut, détail seulement sur demande. Rechercher pourquoi il n'accède pas aux données de l'appli, dans le respect des lois de sécurité (aucune action sensible sur simple instruction conversationnelle).

Ordre : Outdoor/carte → Santé → suppression → Assistant → UX générale. Un commit par lot, build et tests ciblés après chaque lot. L'agent de build a les outils de compilation ; le maître d'œuvre non. Un APK de test local pour le propriétaire est permis, signalé comme essai local ; aucune APK utilisateur, Release ou Bêta Révélation sans son accord.
