# Relais explicites Claude → Work — Android 2027

**PRÉPARATION PLATEFORME — NON NORMATIVE.** Les raccords de ce rapport ne valent aucune adoption Claude. Les preuves historiques restent datées ; le [lot host candidat](PLATFORM-2027-EXPLORER-HOST.md) actualise les statuts, le host et Saver.restore.

Base Work `1e10499e366ca2cd1e80a44a94ac0738c5d6c368`. Snapshot Claude
`125f1e0c970a0e7105e26ba723cdece47fa11ed1`, arbre `c336a1c1b22dab73e27d284220ada3d027a42fa8`.
Fetch natif tenté en premier : authentification GitHub absente ; refs réelles vérifiées par le
connecteur GitHub autorisé. Espace local initial propre. Aucun nouveau commit Claude depuis
l'alignement précédent ; pas de nouveau contrat. Ne pas refaire le diagnostic du workflow
`37846584822`, les attentes Today de `1e10499`, ni les benchmarks des lots 2/3.

## Inventaire dédupliqué

Recherche explicite dans les 21 contrats/rapports du snapshot (72 lignes correspondantes), puis
lecture des sections ouvertes des rapports d'intégration phases 2/3 et des réponses d'alignement.
Les formulations historiques « Work garde l'écran » ne remplacent pas les lois Experience 2027.
Les points clôturés dans un rapport ultérieur ne sont pas remis au travail.

| Relais et source au SHA ci-dessus | Classe | Traitement de ce lot |
| --- | --- | --- |
| `EDITORIAL-2027` §8, `TODAY-2027` §7 : store provisoire, sauvegarde, historique/favoris, chargement | Faisable maintenant | Interface suspend indépendante, binding de snapshot immutable à l'API Claude, commit retournant le gagnant, migration transactionnelle, export/restore/effacement raccordés. |
| `TODAY-2027` §7 : Android/Compose non vérifié, gestes et reprises | Faisable maintenant | Preuve de compilation acquise conservée. Patch plateforme isolé : checkpoint versionné, actions sémantiques sur les deux frises, motion limitée à RESUMED, lectures/favoris/QuoteSheet workers. |
| `EXERCISE-VISUALS-2027` §10, `ANATOMY-V2` §8 : vrai raccord Compose, lifecycle, effets, guide worker | Faisable maintenant | SavedState exercice/guide/tempo, reprise pausée, horloge à baseline neuve, callbacks d'effets live, sémantique, scènes préparées workers. Aucun écran concurrent. |
| `ANATOMY-VISUAL-2027` §5/6 : replay natif et sélection | Faisable maintenant | Validation des DrawOps/bounds/offsets/labels/zones ; transform commun dessin/inverse geste ; scène périmée refusée. Géométrie et pédagogie intactes. |
| `EDITORIAL-2027` §8 : recherche/historique/favoris UI, effort/programme/langage cru | Préparable maintenant | API de références présentes/absentes et snapshot disponibles ; contexte neutre conservé. Aucun écran ni nouveau réglage ; Claude décide leurs parcours et l'utilisation du contexte. |
| `EXERCISE-VISUALS-2027` §10 : typographie des labels, effets opt-in et graphe produit | Préparable maintenant | Labels et zones conservés/validés dans la scène préparée ; état/effet/Canvas prêts. Le host final doit dessiner tous les labels (dont BADGE), transmettre les préférences haptique et TalkBack, puis entrer au graphe consolidé. |
| `ANATOMY-V2` §7 et `ANATOMY-CATALOGUE-DISCREPANCIES` : sites Pain V2 et 71 candidats restrictions | Préparable maintenant | Frontière identifiée : alias/site/latéralité/migration Pain et provenance de décision à spécifier. Aucun candidat anatomique n'est converti automatiquement en règle clinique ; aucune modification de catalogue. |
| `INTEGRATION-REPORT-PHASE3` §7/9 : signalements de segment locaux chiffrés | Préparable maintenant | Réserver au journal : identité parcours/segment, géométrie/version, date source, expiration, consentement et effacement. Contrat de cutover/identité encore requis ; aucune table ou collecte implicite ajoutée. |
| Atlas/Exercise/MapLibre : coûts GPU, halos, jank, geste et Galaxy (`ANATOMY-VISUAL-2027`, `MAPLIBRE-EVALUATION`) | Attendre convergence/recette | Mesures CPU/Skia des lots précédents conservées ; aucun verdict 60 fps, Galaxy ou SQLCipher natif. Pas d'APK dans ce lot. |
| Références ZIP illisibles, relecture professionnelle, corpus/sources (`ALIGNMENT`, `EDITORIAL` §9, rapports) | Attendre dépendance extérieure/cycle | Problèmes déjà documentés ; aucune réparation inventée, aucun contenu remplacé, aucun corpus repris. |
| Extension des cinq guides, atlas produit, navigation par continuité, progression/ABI/registre qualité global | Attendre fin du cycle/gate utile | Pas de fusion Experience inachevée. Les décisions ABI/permissions, export GPX et pause/recréation déjà clôturées par les rapports restent acquises. |

## Cutover Editorial sans perte

`EditorialPersonalStore` est indépendant de Claude et du store concret. Son adaptateur journal
fait les I/O sous `Dispatchers.IO`. Le binding préparé appelle **les sélecteurs Claude inchangés**
(`pick`), puis `commit` ; il retourne la référence effectivement engagée, avec sa date et son
programme d'origine, même si un autre candidat a perdu. L'ancien `show` + `record: Unit` ne peut
pas exprimer ce résultat concurrent ; il n'est pas utilisé par le raccord cible.

L'API synchrone `EditorialStore` sert seulement de **snapshot de lecture** déjà chargé : ses
méthodes de mutation refusent l'appel. Favoris et QuoteSheet sont calculés hors main. Le binding
ne remplace jamais une référence absente/filtrée déjà engagée : `EditorialReference.Missing` et
`EditorialFavoriteReference.Missing` portent les métadonnées originales. Le patch Today signale
l'absence via le message existant ; Claude reste propriétaire du parcours final de récupération.

Migration `editorial-2027/history,favorites` : lire les deux valeurs typées, décoder/valider tout,
refuser versions inconnues, conflits, tombstones et doublons ambigus, puis une transaction journal.
Après commit seulement, vérifier que la source n'a pas changé et retirer les deux clés avec
`commit()` durable. Un arrêt après transaction/avant nettoyage se rejoue sans événement ajouté.
Source corrompue ou ambiguë : elle reste disponible ; aucune liste vide de remplacement.
Le marqueur booléen n'est pas un historique. Aucun texte de citation, conversation ou donnée Santé
n'est écrit dans les preferences. Limite de lecture 16 Mi caractères par clé : dépassement explicite,
pas de troncature.

**Arrêter le writer provisoire lors du cutover.** Sa synchronisation privée et `apply()` ne
constituent pas une exclusion commune au journal ; un ancien writer encore actif est une erreur
de configuration. Source changée pendant import ou réapparue après migration : refus explicite,
sans nettoyage silencieux. Une version inconnue doit recevoir un migrateur relu, pas être ignorée.
La limite historique Claude de 4 200 affichages déjà évincés avant le cutover n'est pas récupérable.

Pas de schéma SQLCipher nouveau : kinds existants format 1, journal personnel séparé du corpus
embarqué. Clé DAILY = jour ; WEEK_TITLE = semaine ISO, **date du premier affichage conservée**
(garantie déjà décidée au lot 3). Deux anciennes lignes hebdomadaires distinctes pour la même
semaine ne sont pas écrasées : import refusé pour résolution explicite.

Export PSBACKUP/CSV : migration avant snapshot. Restore explicite du journal complet : migration
validée avant remplacement (un restore invalide ne supprime pas la source corrompue). Effacement
éditorial/global : nettoyer l'intérim pour empêcher une résurrection, puis effacement journal déjà
existant. Favorites/historique migrés suivent backup/restauration journal ; état temporaire Today/
Explorer suit SavedState, pas PSBACKUP. Auto Backup Android et transfert OS restent désactivés
(`allowBackup=false`, règles existantes) ; réinstallation sans export chiffré n'est pas une garantie.

## Raccords Android préparés, sans fusion

Les helpers neutres Work sont dans `app-ui` ; bindings aux classes exactes Claude et patch minimal
dans `tools/platform-2027/claude-relays-*`. L'overlay est **hors dépôt**, vérifie les quatre blobs
Claude immuables, applique deux seules sources relues (Today/NativeDrawOps), puis vérifie tout le
Work copié, les bindings et l'absence de Kotlin supplémentaire. Il n'est pas présenté comme une
nouvelle preuve de sources Claude inchangées. Le graphe produit Work ne dépend d'aucun module Claude.

Today : checkpoint v1 jour/page logique/IDs de fiche/plan/focus, aucun payload Santé. Focus de
segment appliqué seulement au même plan ; conservé pendant le chargement puis résolu. Modal/rest/
matériel demeurent états UI, pas écritures de démonstration dans le journal. Frises : mêmes événements
du réducteur, actions sémantiques par exercice et jour, grands textes éprouvés sur composants réels.
Motion système observée ; hors RESUMED, animation décorative terminée par snap ; reprise ne réduit
aucun événement et ne rejoue aucune annonce/haptique. L'accès Santé existant ne s'élargit pas.
Le pager conserve la clé logique « Ensuite » pendant un recalcul où sa page est absente, puis la
restaure sans effets de swipe. Une demande explicite de tab reste celle de Claude ; son animation
est annulée/snap lorsque motion/lifecycle change. Les effets Today haptique/annonce ne sont délivrés
que RESUMED. Les gestures/flings Android standards ne sont pas reparamétrés.

Explorer : clé exercice + SHA-256 du guide exact et de la timeline effective (tempo Work déjà
résolu), format v1, pause et scrub relâché à la restauration. Sélection validée contre guide/
taxonomie/visibilité, zoom/pan bornés, valeurs non finies refusées. Lifecycle STOP pause ; Play
explicite reprend avec première frame delta nul. L'horloge n'est jamais celle de la séance.
Les scènes, paths/paints/labels/zones sont préparés sous Default ; toucher et actions accessibles
utilisent les zones dans l'ordre Claude et le même transform que le replay. Une scène d'un ancien
état ne sert à aucun geste. Pas de reconstruction de scène pour le hit-test main.
L'identité de l'explorer producteur est aussi contrôlée : deux guides avec des états identiques ne
peuvent pas échanger leurs zones. Le bridge fournit les effets Android natifs, soumis au réglage
Work pour l'haptique et au lifecycle, sans file rejouée à la reprise. Le host final garde les labels
et le choix de présentation des contrôles ; les alternatives zoom/pan sont uniquement sémantiques.

Petit manque de contrat à communiquer à Claude au prochain alignement : son réducteur n'a pas
d'événement `SelectTarget` pour une sélection accessible explicite. Le bridge natif utilise les
cibles visibles de la scène exacte et les libellés/effets Claude ; cet événement pur éviterait de
maintenir ce très petit raccord de sélection. Aucun changement pédagogique demandé.

## Preuves et limites

Résultats ciblés et commandes : voir fichiers `tools/platform-2027/evidence/relays-*.json` et
le profil dans `tools/platform-2027/README.md`. Tests locaux uniquement. Aucun workflow relancé,
gate complet, APK, Release, micro-bêta ou artefact graphique volumineux.

26 exécutions vertes sur overlay (Work 11 + Editorial Claude 3 + Today 6 + Explorer 6), puis
2 nouvelles exécutions de gardes natives API34/36 sur les cinq guides/deux thèmes : **28** au total.
Les mêmes 11 cas Work passent aussi dans le **graphe produit seul**, sans double-compte.
Contrôle d'overlay positif et quatre altérations refusées. Le contre-test ciblé par méthode doit
terminer son filtre par `*` pour inclure le suffixe `[34]` Robolectric ; le premier filtre n'avait
sélectionné qu'API36, puis les deux SDK ont été vérifiés avec le filtre corrigé.
Le format du patch a été nettoyé des préfixes de contexte vide ; résultat Kotlin vérifié
byte-identique au patch testé, SHA d'origine/final conservés dans la preuve.

Point ponctuel à surveiller au host final : la validation de visibilité lors de `Saver.restore`
utilise l'API scène pure ; son coût de recréation n'est pas isolé ici. Le chargement guide,
préparation des scènes de replay et compilation native restent workers ; aucun hit-test ne
reconstruit une scène sur main. Profiler cette reprise sur Galaxy avant promesse de fluidité.

SavedState/StateRestorationTester/lifecycle simulé et fermeture/réouverture de base Framework
SQLite **ne sont pas** une mort réelle de processus, une mesure SQLCipher natif, un TalkBack
physique ou une recette Galaxy. La suite UI complète consolidée et le host final Explorer/labels
restent pour la convergence ; aucune décision UX/ton/visuel/corpus n'a été prise pour Claude.
