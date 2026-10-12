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
- Résumé ou jour `limited`, après un reçu encore égal à celui du début : `HistoryRead.TooDense`. Un reçu qui a changé entre-temps reste `Refused`. Le seuil de 36 600 jours et l'agrégation par plages ne bougent pas.
- Unités : celles de la série. Pas de conversion silencieuse.

## Cause des 33 264 requêtes, et ce qui a changé

La navigation annuelle appelait `readHealthMetricWindow` une fois par jour occupé, puis une seconde fois pour l'autre source cardiaque. Chaque fenêtre relit le reçu, les têtes, l'emplacement des pages, la somme des octets, l'empreinte de page, le bloc brut si le cache de deux pages ne le tient plus, et les métadonnées de révision. 1 826 jours × 2 sources × environ 9 énoncés donnent l'ordre de 33 000 requêtes. Les 376 lectures de blocs montraient déjà que le cache de pages évitait de redécoder le même bloc à chaque jour : le coût était la répétition des métadonnées, pas une explosion des blocs.

`readHealthMetricAggregation` charge maintenant une plage avec le `current()` déjà en place. Si la vue est limitée (2 000 enregistrements ou 2 Mio projetés), la plage est coupée en deux. Un seul jour encore limité retombe sur les tranches d'une heure, lues par la fenêtre de 25 h qui ne change pas. Les points, les exclusions et les totaux d'intervalle sont ensuite rangés dans le même jour qu'avant. Les deux sources cardiaques sortent de la même passe ; la seconde ligne d'historique retrouve son cache. Un reçu est pris avant les plages et un après : si l'archive ou une correction bouge, aucune source de cette passe n'est publiée ni mise en cache.

L'ouverture froide du résumé n'est pas ce chemin. Ses 1 784 requêtes viennent de l'index de consultation, une page par commit pour qu'une annulation puisse reprendre. Ce découpage n'est pas fusionné.

## Mesures — cinq ans, plusieurs familles

Archive synthétique du 1er janvier 2021 au 31 décembre 2025 (1 826 jours). Familles : fréquence cardiaque fine (8 échantillons par jour, plus 4 le premier de chaque mois sur une seconde source), FC au repos, SpO₂, poids, pas, fenêtre de sommeil, VFC. Le 15 juin 2023 n'a ni repos, ni pas, ni sommeil. Les totaux du test : 14 608 et 240 échantillons cardiaques, 1 825 repos, 60 poids, 1 825 pas, 261 SpO₂, 1 825 fenêtres de sommeil, 60 VFC.

Les temps entourent la lecture. Pour la navigation, le bloc chronométré contient aussi les assertions de compte. Les tas sont des extrémités, pas un pic. Le corpus, les comptes et la méthode sont les mêmes qu'avant le regroupement des plages. Les temps sont une exécution sur cet hôte ; les comptes de requêtes sont la comparaison stable.

| Lecture | Avant | Après |
| --- | --- | --- |
| Ouverture froide, résumé année | 1 852 ms (premier progrès 1 161 ms), 1 784 requêtes, 337 blocs | 1 598 ms (premier progrès 926 ms), 1 784 requêtes, 337 blocs |
| Navigation, FC, cinq ans en années | 2 863 ms, 33 264 requêtes, 376 blocs | 542 ms, 717 requêtes, 338 blocs |
| Navigation, FC, 2024 en mois | 525 ms, 6 709 requêtes, 78 blocs | 157 ms, 123 requêtes, 39 blocs |
| Navigation, FC, janvier 2024 en jours | 51 ms, 591 requêtes, 8 blocs | 17 ms, 35 requêtes, 4 blocs |
| Retour au résumé année | 712 ms, 99 requêtes, 0 bloc | 691 ms, 99 requêtes, 0 bloc |
| Filtre « poids » | 982 ms, 99 requêtes, 0 bloc | 1 001 ms, 99 requêtes, 0 bloc |

L'ouverture froide, le retour et le filtre ont le même nombre de requêtes. Leur temps n'est pas une amélioration du lecteur. La navigation annuelle passe de 33 264 à 717 requêtes, et de 2 863 ms à 542 ms sur cette exécution. Il reste 338 lectures de blocs : les pages qui portent la fréquence cardiaque sont encore décodées, et une plage qui dépasse 2 Mio est coupée après avoir commencé à les lire. Le retour et le filtre restent à 99 requêtes et plusieurs centaines de millisecondes. Le cache ne garde que trois lectures complètes.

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

## SQLCipher

Non exécuté ici. L'archive produit sur un appareil utilise SQLCipher Android 4.19.0. L'AAR ne contient que des bibliothèques JNI Android (`libsqlcipher.so`, liée à `liblog.so` et `libc.so`), pour arm64-v8a, armeabi-v7a, x86 et x86_64. Cet hôte ne peut pas les charger. Les tests unitaires ci-dessus passent par `FrameworkSQLiteOpenHelperFactory` et le SQLite du framework sous Robolectric. Les tests Android natifs qui ouvrent SQLCipher ne sont pas lancés : l'émulateur de cet hôte n'est pas relancé. Aucun temps SQLCipher ni Galaxy n'est déduit des 542 ms.

## Lectures interrompues et corrections

Sur le chemin d'agrégation, pas seulement sur le progrès du résumé : une correction pendant la passe refuse tout le résultat, ne le met pas en cache, laisse l'original en place, et la lecture suivante compte l'exclusion. Une annulation pendant la passe ne publie rien ; la lecture suivante est complète. Deux sources restent deux comptes. Un jour sans enregistrement ne devient pas un zéro. Ces cas sont `HealthHistoryPlatform2027Test` (7 méthodes, 0 échec), en plus du corpus de cinq ans. `HealthDenseHistory2027Test` (3/3) revérifie qu'un changement de résolution réutilise l'agrégat sans relire les blocs, qu'une correction l'invalide, et qu'une annulation pendant le balayage des jours occupés s'arrête.

## Présentation multi-années

L-CL-11 (`ae7b4e7ed2cb10b345c3c5121e45428dabf2bad7`) est qualifié sous conditions au cycle 11. C'est une première utilisation, pas cet écran. La mémoire des indications fermées n'est pas branchée. L-CL-12 (code `6284765`, fiche `d13e573`) est en correction demandée : le Host du produit distingue `TooDense` et `Refused`, l'écran Claude n'est pas importé, et ce diff attend une relecture. Les 717 requêtes et 542 ms restent ceux de `c987cbbc`.
