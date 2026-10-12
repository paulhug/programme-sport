# Convergence Experience 2027 n°3

Branche `chatgpt/samsung-health-android-043`, base Work **81db618f0d30386cdbceaf64ffd5c8d7e53f2c1c**.
Sommet produit Claude strict : **21cc30189c2d5b3bde61c097b43baed904ec0224**.
HEAD du checkpoint = commit contenant ce rapport. Pas de Release, changement de version,
APK utilisateur ni CI complète ; seuls les binaires du banc interne servent à l’instrumentation.

## Borne et conflits

Les neuf commits depuis `15d9cd4` sont lus ; 226 blobs bornés vérifiés avant intégration.
Les nouveaux fichiers sont repris exactement, les raccords Android modifiés sélectivement
sur Work. Aucune fusion du HEAD futur. Premier HEAD Claude observé : `17e3a949072d6124626d58df9cf2f8f3a58b3ec2`,
ajout Wikisource postérieur exclu. Dernier HEAD observé :
`bf4bed0a259e8466de4993c07e8fb9aa9dfb3304`. Les deux commits `17e3a94` et `bf4bed0`,
relus pour coordination sans nouveau P1 compatible, sont volontairement exclus. Voir `evidence/experience-convergence-2027-3/source-boundary.json`
pour commits, blobs, empreintes et exclusions.

L’Experience Claude reste autoritaire ; les hôtes conservent le runtime, les permissions,
le verrouillage, la confidentialité et la vérité durable Work. Le catalogue, ses restrictions,
les cinq guides complets et les six fichiers natifs protégés ne sont pas réécrits.
Aucune nouvelle dépendance produit ni modification de schéma/format.

## Pédagogie et tempo

**201/201 IDs** : 196 fiches essentielles dans `pedagogy/` et cinq guides complets dans
`guides/`, ensembles disjoints. Index/JSON parsés, français et Unicode conservés, absence
et `coached=false` rétrocompatibles ; 57 fiches `coached=true`. Aucun avertissement supprimé,
aucun « sûr seul » déduit de false/absent. Les fiches sont chargées à la demande et mises en cache.
Le fallback catalogue et le lecteur de guides complets restent accessibles dans une seule fiche.

L’inventaire régénéré distingue FULL et ESSENTIAL sans noter la qualité de la prose ; le graphe
reste fondé sur les IDs et usages réels. Quatre contrôles Python dépendants rejoués : couverture,
IDs/CSV, déterminisme et refus de preuve Android périmée. Les 71 écarts anatomie/restrictions
WC-PEDAGOGY-C03 restent observations ouvertes, sans ajout de restriction.

`TempoInput` accepte `3111`, `3-1-1-1`, `3 / 1 / 1 / 1` et les formes trois champs prévues,
avec `X` explosif. Même sémantique de phases que les lecteurs Claude ; aucune normalisation du
champ persistant. Le test croisé passe par le vrai éditeur, repository, Explorer et runtime de
séance pour cinq écritures, avec des contre-exemples numériques invalides, dont phases actives nulles. Chaque séance fixture est
explicitement close avant la suivante ; le runtime refuse toujours deux séances actives.

## Outdoor, plateforme et invariants

`OutdoorRoute2027`/`RouteProfile2027` remplacent le profil du planificateur. L’inspection conserve
la position et l’altitude originales : aucun arrondi utilisé comme nouvelle mesure. Les scénarios
anciennement portés par `ElevationChart` sont reportés sur le nouvel instrument ; composant
inutilisé retiré après preuve de la nouvelle surface.

Le suivi monte `OutdoorOuting2027` en plein écran et cache les barres du shell. Sa scène consomme
les mêmes entrées et le profil déjà calculé hors Main ; un profil absent reste absent. « Voir le
parcours » et Retour système gardent le suivi ; « Arrêter » arrête le contrôleur de localisation.
Le suivi/GPS demeurent éphémères selon le contrat : aucune reprise de localisation implicite.

`rememberRetainedOutdoorMap` déplace une seule composition de carte entre les slots. Un changement
de hauteur ne refait plus le fit caméra ; seuls les changements de contenu/origine ou le premier
layout le demandent. Les callbacks de style tardifs sont refusés après destruction ou remplacement.
Les compteurs internes de création/destruction ne contiennent ni View, Context ni coordonnées.

`RouteController` borne les boucles alternatives à **12**, conserve l’ordre d’arrivée et retire les
plus anciennes sans erreur. L’écran rend le retrait explicite. Les tests couvrent 0/1/12/13/50,
recalcul, paramètres nouveaux/anciens et nouvelle instance ; pas de croissance de collections.
Les segments d’un GPX ne deviennent pas artificiellement des alternatives bornées.

**WC-OUTDOOR-C04 — BUG CORRIGÉ, P1 intégrité** : une publication ayant déjà passé le contrôle
de génération pouvait réexécuter son CAS après invalidation et rétablir une ancienne géométrie.
Contre-test réellement rouge puis vert : contrôle, publication et invalidation partagent maintenant
une frontière synchronisée. Pas de décision Experience ni nouveau seuil physique.

Le mapper offline privilégie le manifeste publié CURRENT/OUTDATED pendant téléchargement,
annulation ou échec d’un remplacement. Les erreurs de sélection/ouverture invalident le manifeste ;
un paquet partiel n’est jamais prêt. Aucun moteur offline ni format de paquet reconstruit.
Édition/undo, IDs stables, invalidation de l’ancien tracé, export GPX, provenance et segmentation
inconnue conservés. Une position insuffisante n’invente ni progression ni distance restante ;
aucune altitude GPS ne remplit les trous du profil, aucune promesse « route sûre ».

Les modules candidats map-v2/navigation-v2/route-safety-v2/route-export-v2 restent hors du raccord
produit comme arbitré. Aucun signalement exposé, donc aucun stockage additionnel inventé.

## Passe transversale et Editorial borné

Corrections de la passe Claude reprises jusqu’à la borne ; Today, Santé, Entraînement, Programmes,
Progrès et Assistant gardent leurs hôtes Work. `originals-2.jsonl` et `shards.txt` de la borne
sont inclus : corpus **664 entrées**, IDs uniques, parsing/recherche/provenance testés.
Favoris, historique et sélection personnelle restent séparés du corpus, sans migration.
Les citations Wikisource des deux commits futurs ne sont pas intégrées.
Le parcours à police200% a montré que les actions d’une longue citation sortaient de la zone
visible : la même feuille devient défilable, sans modifier les textes ni sa hiérarchie. Le test
atteint réellement favoris, historique, recherche et retour avec1600 références synthétiques.

Une seule `AssistantCommitGate` dans domain-model ; aucune copie Experience à ressusciter.
La frontière repository commune aux connexions, consentement Santé, brouillon hors Bundle,
clock monotone et sauvegardes fail-closed restent acquis. **SEC-O2 : DÉCISION PROPRIÉTAIRE**,
aucune trace cachée de purge ni changement de sémantique de backup.

## Validation

**147 cas JVM, 96 cas Robolectric API34 et quatre contrôles Python** distincts terminés sans
échec, indexés dans `validated-cases.json`. Les147 incluent141 des modules métier et six cas
JVM du module Android (ressources, lifetime et mesure). Les28 cas initiaux et71 cas de
régression conservés sont dédupliqués ; les méthodes corrigées sont remplacées par leur export
final vert. Plusieurs campagnes ciblées : aucune campagne interrompue ni SDK filtré ne compte.
Le test backup utilise le helper existant qui laisse avancer Main ; le test Progrès attend ses
faits calculés hors Main. Aucune garantie repository modifiée pour faire passer ces fixtures.

**Vraie compilation Android Samsung verte**, avec `assembleDebug`, `assembleDebugAndroidTest`
et `data-local:assembleDebugAndroidTest` pour le seul banc interne. Les202 ressources (index,
196 fiches, cinq guides) sont retrouvées et comparées octet pour octet au contenu de l’APK debug.
AAR officiel1.1.0 empreinté, Gradle9.6/JDK21, toolchain module/test JDK17. Les distributions
restaurées sont officielles et épinglées ; le relais Maven local ne substitue aucune dépendance.

**Trois smokes natifs frais validés SQLCipher JNI et Keystore Android réel** : reopen exact,
purge entre deux connexions sans résurrection et journal de séance avec replay/origine monotone
incertaine. `native-library/results.json` exige3/3, zéro échec/ignoré et empreinte de l’APK installé.
**Six smokes plateforme frais validés instrumentation**, même émulateur : toutes les201 fiches
chargent depuis l’application installée ; vraie Activity recreation, service/notification stale,
package prêt/partiel après reopen et frontière consentement Santé→enveloppe modèle après rebuild.
Le cas **MapLibre JNI** utilise le retained host de production et `OutdoorOuting2027` dans
MainActivity : six transitions, même vraie MapView, caméra45,2/6,2 et zoom12,25 conservés,
une création puis une destruction, aucune ressource distante activée. Il ne prétend pas exercer
le parcours complet du shell sur JNI : celui-ci, ses boutons et Retour sont prouvés séparément
sur Robolectric. `native-platform/results.json` exige6/6, zéro échec/ignoré et les empreintes
application/test réellement installées. Neuf cas natifs frais au total.

Les33 cas natifs acquis81db618 restent
leurs preuves historiques ; aucun force-stop, reboot ou Galaxy n’est revendiqué à nouveau ici.

## Mesures ciblées et limites

Préparation JVM Java17, cinq répétitions sauf premiers chargements : index froid21,97ms,
fiche froide27,96ms, lookup chaud0,0012ms ; 196 fiches56,36ms ; delta heap approximatif322848octets.
Profil20k points médiane8,70ms ; GeoJSON12alternatives×2000points+tracé20k,791825octets,
médiane79,79ms. Cela motive le calcul hors Main ; aucun seuil de performance artificiel.
Le cas de mesure est terminé vert et son export conservé. Parcours hôte réels jusqu’aux semantics :
Today→Santé→Assistant→retour420ms et phrase→bibliothèque676ms, incluant les synchronisations
Compose/Robolectric ; aucun équivalent de frame-rate ou latence Galaxy.
Aucun chiffre GPU/batterie/Galaxy déduit des temps JVM ou des attentes des tests Compose.
Mesures SQLCipher fraîches sur émulateur API34 x86_64,2cores TCG sans KVM, Keystore logiciel :
cold open35,91s (n=1), transaction3,58s (n=1), warm reopen médiane13,10s (n=3), runtime restore
719,53ms (n=1). Premier boot lent, hôte8GiB avec pression mémoire et rendu Swiftshader : mesures
de ce banc, aucune qualification de vitesse ni comparaison Galaxy. Les échantillons bruts sont
conservés dans le résultat natif, aucune médiane artificielle pour un échantillon unique.

Police200% et thème sombre exercés sur fiches/sortie ; cibles et semantics structurelles testées.
TalkBack parlé, plein soleil, pouce, GPS/OEM, physique du pinch/pan/drag restent **À VALIDER GALAXY**.
P46-01/02/03 restent ouverts ; TEE/StrongBox, reboot/LMK/power-loss/ENOSPC/fsync et modèle réel
P46-05 gardent les limites du rapport natif. Les exports natifs historiques manquants ne deviennent
pas validés par cette convergence.

## Rejouer uniquement un chemin modifié

`tools/platform-2027/experience-convergence/third-wave.sh` liste la compilation et les suites
ciblées ; `tools/native-durability/{run,platform}.py` fournit les smokes sur installation jetable.
Voir les preuves JSON et les commandes finales pour sélectionner les méthodes nécessaires.
`python tools/pedagogy/build_pedagogy_inventory.py build --platform-facts app-ui/build/pedagogy/android-sketches.json`
régénère la matrice, après `PedagogyInventoryPlatformTest` si ses sources Android ont changé.

Relais fermés localement : **CW-PEDAGOGY-001/002, CW-OUTDOOR-001/002/003**.
**WC-OUTDOOR-C04** corrigé ; **WC-ASSISTANT-C04** déjà fermé et préservé. Limites Galaxy,
WC-PEDAGOGY-C03 et SEC-O2 restent explicitement ouverts selon leurs contrats.
