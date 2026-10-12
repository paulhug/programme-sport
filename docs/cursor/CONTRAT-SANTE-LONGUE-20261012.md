# Contrat Santé longue — 12 octobre 2026

Pour Claude. Ce n'est pas une interface nouvelle. Les lecteurs et l'historique existent déjà. La présentation multi-années reste la sienne, à qualifier avant intégration.

Mesures de ce fichier : `HealthLongArchive2027Test`, JDK 17, `--dependency-verification=strict`, Robolectric SDK 34, SQLite du framework. Ce n'est ni SQLCipher, ni ART, ni une archive Galaxy.

## Pourquoi une famille s'arrête à trois mois

Les puces d'une famille sont semaine, mois et 3 mois (`SANTE_FAMILY_PERIODS`). Le compositeur de famille consomme les mesures brutes du tableau de bord, y compris la plage habituelle. Lui donner des seaux ferait perdre cette fidélité. `readDashboard` refuse la fenêtre entière quand elle dépasse son budget : aucune synthèse partielle.

La page d'une mesure a déjà l'autre chemin. « Tout l'historique, par années et mois » et l'état « Cette période se lit par mois ou par années » ouvrent `HealthHistoryHost2027`. `MainActivity` ne passe pas `openHistory` : l'hôte interne est le chemin produit, dès que les bornes de l'archive sont connues.

## Raccord de ce cycle

Quand la famille est refusée, l'écran demande `readHealthSummary` à la résolution mois, sur la fenêtre affichée seulement. Il liste les séries de cette famille que le résumé a réellement trouvées.

- Série scalaire : nombre d'observations, dernière valeur originale, source, exclusions si le compte est complet. La somme du seau n'est pas affichée.
- Échantillons fins, connus seulement par un descripteur : nom et source. Ni compte, ni total. Le descripteur est une identité, pas une dernière valeur vérifiée.
- Deux sources restent deux lignes.
- Le geste ouvre l'historique déjà monté si les bornes sont connues, sinon la métrique à l'échelle année.
- Si le résumé est refusé, ou s'il ne trouve aucune série, l'écran reste sur le refus. Rien n'est remplacé par zéro.
- « Voir une semaine » reste disponible. Aucune puce année n'est ajoutée à la famille.

Le texte du contrat produit est `docs/contracts/HEALTH-2027.md`, section 6.

## Ce qu'une colonne d'historique peut dire

Déjà tenu par `readHealthHistory2027` et `HistoryRead` :

- Extrêmes et dernière valeur : des observations réelles, pas une moyenne inventée.
- Compte : observations retenues. Une exclusion le diminue. L'original reste dans l'archive.
- Quantité par intervalle : `verifiedTotal` seulement si chaque jour du seau a des intervalles reçus qui couvrent la fenêtre, sans anomalie. Un jour partiel, un chevauchement ou un jour absent ne deviennent pas un total. L'absence n'est pas un zéro.
- Révision pendant la lecture, ou annulation : `HistoryRead.Refused` pour tout le résultat.
- Unités : celles de la série. Pas de conversion silencieuse.

## Mesures — cinq ans, plusieurs familles

Archive synthétique du 1er janvier 2021 au 31 décembre 2025 (1 826 jours). Familles : fréquence cardiaque fine (8 échantillons par jour, plus 4 le premier de chaque mois sur une seconde source), FC au repos, SpO₂, poids, pas, fenêtre de sommeil, VFC. Le 15 juin 2023 n'a ni repos, ni pas, ni sommeil. Les totaux du test : 14 608 et 240 échantillons cardiaques, 1 825 repos, 60 poids, 1 825 pas, 261 SpO₂, 1 825 fenêtres de sommeil, 60 VFC.

Les temps entourent la lecture. Pour la navigation, le bloc chronométré contient aussi les assertions de compte. Les tas sont des extrémités, pas un pic.

| Lecture | Temps | Requêtes | Requêtes de blocs bruts | Tas avant → après |
| --- | ---: | ---: | ---: | --- |
| Ouverture froide, résumé année | 1 852 ms (premier progrès 1 161 ms) | 1 784 | 337 | 117 432 832 → 207 932 872 |
| Navigation, FC, cinq ans en années | 2 863 ms | 33 264 | 376 | 207 932 872 → 261 640 816 |
| Navigation, FC, 2024 en mois | 525 ms | 6 709 | 78 | 262 689 680 → 127 839 184 |
| Navigation, FC, janvier 2024 en jours | 51 ms | 591 | 8 | 127 839 184 → 149 507 136 |
| Retour au résumé année | 712 ms | 99 | 0 | 149 507 136 → 178 834 432 |
| Filtre « poids » | 982 ms | 99 | 0 | 178 834 432 → 189 398 576 |

Le retour et le filtre ne relisent pas les blocs bruts. Ils ne sont pas instantanés : 99 requêtes et plusieurs centaines de millisecondes. Le premier progrès de l'ouverture froide est un progrès d'index, pas l'apparition des valeurs utiles.

Vérifié par le test, pas seulement décrit :

- Les comptes scalaires du résumé année égalent les enregistrements écrits. La FC fine n'y a pas de compte : elle n'est pas une tête scalaire.
- Unités conservées : bpm, kg, count.
- Le 15 juin 2023 est absent des jours de pas. Le 1er juin 2024 et le 26 octobre 2025 (changement d'heure) ont un total de pas vérifié égal à la valeur écrite.
- Une exclusion retire une FC au repos du compte annuel et laisse l'enregistrement original en place.
- Après fermeture et réouverture, la clé, l'heure, la provenance, l'instant d'import et le nombre du poids sont ceux qui ont été écrits. Le JSON du champ peut être la forme canonique du stockage, pas une copie octet à octet.
- Une fenêtre plus longue que 36 600 jours est refusée en bloc par `familySeriesDoors`.
- Les portes famille séparent les deux sources cardiaques, laissent le compte des échantillons fins vide, et ne créent pas de ligne pour une nutrition absente.
- Ces lectures n'écrivent ni le journal ni une sauvegarde.

Le fichier de mesures est `app-ui/build/reports/experience-2027-native/long-archive-families.json`. Il n'est pas versionné.

## Synchronisation Health Connect

Rien n'est reconstruit. Les états déjà tenus :

- Automatique : `HealthAutoStatus` dit désactivé, prêt, lecture, aperçu à vérifier, aucun nouvel élément, vérification en attente, autorisation absente, service indisponible, reprise, ou lecture suspendue.
- Dernière lecture : `SyncHubScreen` affiche `SyncRuns.sentence` et le bouton « Vérifier maintenant ». Si une autre lecture tient le verrou, le compte rendu précédent reste. Rien n'est consigné sans avoir lu.
- Reprise et erreur : les phrases d'indisponibilité, d'interruption et de reprise sont celles de `healthAutoStatus`. Le moteur `HealthSync` distingue pause, déconnexion et effacement. La confirmation n'est pas faite à la place de la personne. L'aperçu non confirmé n'entre pas au journal.
- Fenêtres : l'import Health Connect consulte par fenêtres de 28 jours. Le bouton « Désactiver la synchronisation automatique Health Connect » retire le réglage automatique. La confirmation reste un geste séparé.
- Samsung direct et Health Connect restent deux canaux. Aucune promesse de flux Samsung instantané n'est ajoutée.

Ce cycle a rejoué `HealthSyncTest` : 4 méthodes, 0 échec, JDK 17. Ce sont les phrases du moteur sur des faits synthétiques (à jour avec l'heure de la dernière lecture, confirmation jamais automatique, pause distincte de la déconnexion et de l'effacement, autorisation retirée). Ce n'est pas un parcours Health Connect sur un téléphone. L'absence de perte silencieuse côté archive est celle du test long : refus en bloc, original conservé après correction, rien au journal avant relecture. Elle n'est pas une mesure Galaxy.

## Présentation multi-années

L-CL-11 (`ae7b4e7e`, PR #31) est une première utilisation, pas cet écran, et n'est pas qualifié. Ne pas l'intégrer. Les états à reprendre, quand une fiche qualifiée les nommera, sont `HistoryRead`, `HealthSummaryBucket` et `FamilySeriesDoor`.
