# Reprise — convergence 2027 en qualification

Directive propriétaire du 20 octobre : intégrer N1–N9 sur la branche existante, élargir N7 à l’aisance aquatique, suspendre les nouveaux travaux N8, réutiliser Samsung/Health Connect. [Réception active](docs/evidence/convergence-2027-20261020/RECEPTION.md).

Branche `codex/studio-coach-20261020`, [PR brouillon146](https://github.com/paulhug/programme-sport/pull/146) vers #112. Sources intégrées publiées `1761457d9d20c9b9832de33fbced99c10d4c43fe` ; compilation hôte run39506304715 et natif run39506304695 en cours au checkpoint. Le présent delta corrige le raccord des parcours Outdoor au lecteur canonique paginé et protège les mesures aquatiques avec la protection fenêtre Santé existante ; nouvelle qualification nécessaire sur ce delta.

Outdoor #145 `770bc03b1a3a936e3271c2e7b5ab6171d984361f` incorporé sélectivement, sans modifier sa branche ni écraser les corrections Studio. Réparation des écritures après panne et des callbacks UI ajoutée. Journal, carte et moteur GPS existants uniques. N7 : préparations/bilans corrigibles, activité réelle canonique, distinction déclaration/pratique/avis d’enseignant/mesure importée. Aucun apprentissage avancé sans enseignant, aucune métrique assimilée à une compétence. N8 conserve uniquement la pratique facultative de gestes déjà appris.

Les 3 822 tests et le reçu Android ressources précédents restent historiques : ils ne qualifient pas cette intégration. Première compilation intégrée `4158aecd` arrêtée avant tests sur deux smart casts intermodules, corrigés explicitement. PHANTOM-02 reste ouvert : verrou SQLite non reproduit, cause inconnue. Appareil Galaxy déclaré, aucune preuve physique de connexion, de mesure piscine, d’audio/Bluetooth ou de GPS de terrain. Aucun APK utilisateur, Release, fusion main/Samsung ni nouvelle signature.

## Checkpoint historique, remplacé pour le périmètre actif

# Reprise — Studio multisport reçu sur hôte, ressources reçues sur Android

Branche `codex/studio-coach-20261020`, [PR brouillon146](https://github.com/paulhug/programme-sport/pull/146) vers #112. Base inchangée `3011d900face23e233b144ac6d8334563cd377b4`. Vérifier le HEAD réel avant écriture ; les commits documentaires suivent les sources qualifiées.

## Résultat actuel

N4 : modèles, brouillons, bibliothèque recherchable/paginée (200 modèles éprouvés), duplications, déplacements, suppression/annulation par révision conservant les activités ; vrais supersets alternés et phases multisports dans le moteur canonique. N1 : épreuves, ordre, récupération après la fin de tentative, résultats réels et reprise. N2 : cible ou référence préparée avant START GPS, modification, pauses, passages admissibles, sauvegarde/restauration et retrait sans supprimer la trace. N3 : voix française locale commune avec Outdoor, arbitrage et focus sans replay ni validation automatique d’effort. N7 : passages techniques crawl pour nageurs autonomes, mesures manuelles, progression déclarative et objectifs canoniques. N8 : rounds personnels de boxe sans contact, préparation physique, bilan réel et planning club existant.

[Parcours, preuves et limites](docs/evidence/studio-coach-20261020/MULTISPORT-RECEPTION.md).

## Qualification reçue

- **Code applicatif `10c21ca8f6b69d2d8b6083d917c16a37aecb49ec`**, [campagne39486827432](https://github.com/paulhug/programme-sport/actions/runs/39486827432) : compilation et ciblés réussis, puis **3 822 tests consolidés / 612 classes / neuf modules, zéro échec, erreur ou ignoré**. Fin à 20:15:30 UTC le 20 octobre 2026. [Reçu XML vérifié](docs/evidence/studio-coach-20261020/consolidated-24-receipt.json).
- **Natif `d60b1f3a20bcf2816e1784d4433ddcf366bb11c5`**, [campagne39488264503 tentative2](https://github.com/paulhug/programme-sport/actions/runs/39488264503) : **1/1 instrumentation ressources**, catalogue203 chargé dans l’application installée sur API34 x86_64 KVM. [Reçu, SHA sources et APK vérifiés](docs/evidence/studio-coach-20261020/native-25-receipt.json). Depuis le code hôte, seules documentation et sélection du banc changent, pas les sources applicatives/tests. Le premier essai a échoué avant compilation sur l’archive SDK officielle ; un seul retry a réussi, reçu de l’échec conservé.
- Local : 82 tests Python de banc, 3 tests de ressources, CI/auto-déclenchement/journal/navigation/illustrations et comparaison de 2 381 fichiers distants réussis. Aucun verdict Android physique déduit des tests hôtes ou scripts.

Les verdicts historiques restent attachés à leurs SHA : premier ciblé de 216 tests vert, ancien consolidé 3 746/3 rouge ; second consolidé 3 779/7 rouge puis ciblés 114/1 et 217/1 avant corrections. Le nouveau général 3 822/0 reçoit les corrections sans effacer ces reçus. Diagnostic journal 17/17 sur l’ancien SHA 2c49c900 : verrou SQLite non reproduit, cause inconnue. PHANTOM-02 et reçu78 `d02e6d0b` / run39431832673 restent distincts ; ne pas les refaire pour ce lot.

## Limites et suite

Le nouveau verdict ART porte sur les ressources, pas sur tous les nouveaux parcours. Restent à qualifier sur appareil : audibilité, Bluetooth, musique/appels, veille/verrouillage, gants et GPS réel. Brouillon : dernières frappes non garanties avant écriture de 600 ms. N7 ne certifie pas la technique et ne mesure aucune distance automatiquement ; N8 est limité à la boxe sans contact déjà apprise. La voix ne valide jamais l’effort. Le planning ne lance pas automatiquement un modèle.

Sources reçues et figées ; aucune nouvelle campagne générale ni fonctionnalité à ajouter sans nouveau besoin ou défaut démontré. PR brouillon conservée. Aucune fusion main/Samsung, APK utilisateur, Release, signature de distribution, secret ou permission sensible autorisés par ce checkpoint.

## Convergence relue

Outdoor #145 : **770bc03b1a3a936e3271c2e7b5ab6171d984361f**. Dernier delta documentaire : XML OpenDataReplay 15/15 lu ; rapport engine 1 646 / UI 1 398 réussis et deux échecs connectors préexistants. Ces deux corrections existent déjà dans le premier lot Studio de 216 tests ; cela ne qualifie pas leur future intégration Outdoor. [Réserves statiques actuelles](docs/evidence/studio-coach-20261020/OUTDOOR-RECEPTION.md) sur publication successive après panne et erreurs d’écriture de certains callbacks, sans injection exécutée ici. Aucun code de GrokBot incorporé ; il garde N5/N6/N9.

Claude garde esthétique et illustrations. HEAD relus inchangés : `dabe4ec655cea975d9e5e496c67b638244375ab7` et `7e57f393d3c58d058dc361ec47dffd9f1826463c` ; L-CL-29 déjà dans le socle. Les 201 illustrations historiques restent intactes, absence explicite pour crawl/boxe. N10–N17 et F9 restent réservés à 2028.
