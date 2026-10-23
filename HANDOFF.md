# Reprise courante — Outdoor 2027

Code Outdoor publié **`fe639219ee8a7b5306437ff9526c77f0410e13ec`**, après `827f3155`, PR brouillon #146 sur la même branche. [Fonctions, sources exactes et limites](docs/evidence/outdoor-production-20261023/RECEPTION.md).

Huit fichiers de production : acquisition multi-fournisseurs annulable et relance bornée, sélection des fix tenant compte de la précision et de leur âge réel ; carte branchée sur le GPS d'enregistrement sans second suivi ; variantes de trajet conservées en mémoire et classement chemin appliqué ; restrictions de nœuds OSM et cotations techniques conservées ; callbacks retirés refusés avant écriture, changement de précision réinscrit et sortie interrompue protégée contre l'ouverture d'une autre trace. NativeMap.kt/MapLibreRouteRenderer.kt et périmètre PMTiles Grok non modifiés.

**Qualification indisponible** : unique tentative hôte 39923304606 échouée en deux secondes avant toute étape, sans runner ni artefact. Dernière garde de précision publiée avec `[skip ci]` afin de ne pas répéter la campagne dans la même panne. Aucun résultat Kotlin/Android revendiqué. Dépendances locales incomplètes et réseau Corretto seulement. Reprendre compilation/ciblés Outdoor existants lorsque l'exécution est rétablie, puis natif pertinent. Pas de nouveau banc. Symptômes physiques Galaxy non déclarés résolus.

Directive propriétaire 21/23 octobre prioritaire : finaliser N1–N9, aucune nouvelle idéation obligatoire ; PR documentaire #147 distincte et non fusionnée. Grok régional observé `20056e15`, Claude `d90aa42d`, aucune écriture sur leurs branches. Aucune APK utilisateur, Release, fusion, permission, clé, signature ou politique de sauvegarde modifiée. PHANTOM-02 et SEC-O2 ouverts. Le cycle précédent ci-dessous reste acquis, ne pas le reconstruire.

## Passation précédente conservée — Santé, Assistant et fichiers

# Reprise — fonctions Santé, Assistant et fichiers publiées, réception bloquée

Branche `codex/studio-coach-20261020`, [PR brouillon #146](https://github.com/paulhug/programme-sport/pull/146), base #112. **Code courant : `4697263a19f889ffb74abab09100bae93d856d8e`**. [Bilan des fonctions, code exact et réserves](docs/evidence/reliability-20261023/RECEPTION.md), [22 fichiers de production et empreintes](docs/evidence/reliability-20261023/production-files.json). Les développements des cycles précédents sont acquis ; ne pas les reconstruire.

Santé : lecture multi-sources allégée, cache mémoire partagé et projections persistantes exactes **par mois** dans les réglages chiffrés existants. Après synchronisation quotidienne, correction ou révision fournisseur, seuls les mois touchés doivent être recalculés. Reçu global avant/après, sources et originaux préservés, état Reading pendant provenance/calcul. Synchronisation : dates véritables et priorité de lecture forcée corrigées.

Assistant : propriété des tours/préparations au changement de fil, rejeu daté et contexte utile frais par demande, sans mesures personnelles permanentes dans la préface. Questions généralistes préservées pendant recalibrage sportif, pagination ancienne incrémentale et changement de modèle observé. Installation/préparation ne sont pas une inférence réussie.

Fichiers : aperçu/sélection/lecture TCX dans AppModel, erreurs et annulation cohérentes, confirmation seule écriture ; opérations documentaires Outdoor conservées à la recréation, tampons/mots de passe hors Bundle. Orientation photo appliquée aux pixels avant suppression GPS. Export JSON borné **pendant** l'encodage, avant allocation du dépassement de 50 Mio, format/chiffrement inchangés.

## État exact de réception

Les deux échecs hôtes précédents sont traités : défaut d'allocation avant limite d'export ; assertion historique Assistant mise en cohérence avec contexte au tour consenti. La protection native du marqueur reste intacte : Santé/fichiers passent désormais avant le nettoyage terminal Outdoor. Ces dernières corrections **n'ont pas encore été compilées ni exécutées**.

Le 23 octobre, campagnes [hôte 39917446742](https://github.com/paulhug/programme-sport/actions/runs/39917446742) et [Android 39917446781](https://github.com/paulhug/programme-sport/actions/runs/39917446781) terminées en échec avant toute étape, sans runner affecté ni artefact. Cause précise inaccessible ; ne pas supposer quota, facturation ou défaut du code. [Constat](docs/evidence/reliability-20261023/current-ci.json). Aucune relance identique effectuée. Cache local insuffisant et réseau limité à Corretto empêchent la compilation locale.

À reprendre une fois l'exécution rétablie : compilation/ciblés de ce code, puis réception consolidée ; recevoir les mesures du cache mensuel, réouverture de cinq ans, ajout quotidien et correction sur le scénario million de points existant. Pas de nouveau banc ni d'investigation PHANTOM répétitive.

Preuves précédentes conservées : ee22a153 compilation/ciblés verts, consolidation 3928 tests dont deux échecs ; c59beb38 quatre anciennes suites natives 33 exécutions vertes, Santé/fichiers non exécutés. Ni ces résultats ni les 3918/33 de la convergence ad7d34bc ne qualifient 4697263a. Première lecture historique 78 779 puis 44 475 ms ; coûts finaux non reçus.

## Réserves

PHANTOM-02 ouvert, cause non démontrée ; SEC-O2 inchangé. Poids Gemma, SDK Samsung officiel 1.1.0 et Galaxy absents : aucune conversation réelle, liaison Watch Ultra 2, sélecteur OEM ou qualification physique annoncée. Protocole physique borné existant conservé. Grok traite la carte régionale séparément ; aucune réception ni modification de son périmètre. Claude `claude/bold-bardeen-dq1fup` vérifié `d90aa42d`, aucun relais nouveau pertinent.

Aucune APK utilisateur, Release, fusion, clé/signature/secret, permission globale, format de sauvegarde ou schéma modifié. Continuer le code utile ; les tests servent à prouver les améliorations, pas à créer un nouveau chantier.
