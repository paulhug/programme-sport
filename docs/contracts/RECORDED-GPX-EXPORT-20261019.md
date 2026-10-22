# Export GPX de la trace enregistrée — CV-OUTDOOR-12

Branche `grok1/recorded-gpx-export-20261019`, issue de `grok1/measured-outdoor-trace-20261019` @ `d39430b734a3a3f92f8eeca42c00b92168e95116` (PR #118).
Ce n'est pas l'export d'un itinéraire prévu, ni le découpage multipartie. La PR #112 n'est pas touchée.

## Refus sans ligne

`RecordedTraceExport.exportable` exige au moins un segment `MeasuredTrace.legs` de deux positions `ACCEPTED` ou `STILL`. Vide, un seul point, ou points isolés (trou, saut, autre usage refusé) : `prepare` lève `Refused` et n'écrit aucun XML. La consultation CV-OUTDOOR-11 reste : statut `NOT_DRAWABLE`, `drawnLengthM` nul, aucune activité ajoutée.

Le panneau n'ouvre `CreateDocument` qu'après `exportName`, qui refuse déjà. `export` relit le journal et refuse encore avant `openOutputStream`. Une sortie non `STOPPED` lève `NOT_FINISHED` : aucun nom n'est proposé.

## Nom

`programme-sport-trace-yyyy-MM-dd-HHmmss-<zone>-<id>.gpx`

- Horloge : `OutingMetadata.consentedAt`. Le modèle n'a pas de fuseau. L'appel réel passe `zone = null` : l'heure est UTC et le nom contient `-UTC-`. Un `ZoneId` n'est formaté que s'il est fourni.
- Identifiant : l'id de la sortie, caractères hors `[A-Za-z0-9._-]` retirés, 40 caractères. Les id réels sont des UUID, donc conservés entiers. Le titre n'entre pas dans le nom.
- Même id et même `consentedAt` : même nom. Deux id : deux noms.

## SAF

`CreateDocument("application/gpx+xml")`, puis `openOutputStream(uri, "wt")`, `write`, `flush`. Le message `WRITTEN` n'est posé qu'après ce retour sans exception. Il dit que le fichier n'est pas une nouvelle activité du journal.

| Cas | Message | Octets |
|---|---|---|
| Sélecteur annulé, ou pas d'URI | `CANCELLED` | aucun écrit par l'application |
| Refus après le sélecteur (plus de ligne, trace absente, plus terminée) | `REFUSED_AFTER_PICKER` | flux non ouvert. Le sélecteur a pu créer un fichier vide. |
| `openOutputStream` / écriture / `flush` en échec | `INTERRUPTED` | fichier peut être vide ou partiel. Pas d'atomicité démontrée. |
| Biométrie refusée | phrase déjà dans `ProtectedActionAuthentication` | le rappel d'écriture n'est pas appelé |
| `write` + `flush` revenus | `WRITTEN` | pas un `fsync`, pas un remplacement atomique |

`wt` tronque. Une coupure au milieu laisse un fichier incomplet. Ne pas le prendre pour une trace exportée.

## Coût — synthèse JVM, pas un Galaxy

Oracle : la boucle de `d39430b7`. Médiane de 3 passes après un échauffement, un processus, 20 000 points synthétiques et 400 marques. Ligne brute du test :

`EXPORT_COST points=20000 marks=400 naive_ms=376.257303 indexed_ms=1.790635 memory_pass_ms=6.124034 one_journal_read_ms=72.813412 five_journal_reads_ms=144.300778`

| | Avant | Après |
|---|---|---|
| Segments | boucle `marks.any` dans chaque échantillon | index `afterSamples` + recherche dichotomique des marques sans indice |
| 20 000 × 400 | 376 ms | 1,79 ms |
| Égalité | — | listes identiques, y compris 400 marques sans indice et horloges inversées sur les petits cas. Dates, coordonnées, nombre de `<trkseg>` inchangés. `RecordedGpx.write` est le XML de `prepare`. |
| Carte en direct | `MeasuredTrace.read` à chaque changement de `recordingState.samples` : relecture du journal. Une lecture de ce lot : 73 ms. Cinq lectures d'affilée : 144 ms. | si la session en cours a le même id : copie `summary().samples` (`toList`) et `marks.toList()` sous le mutex déjà pris, puis `fromSamples` hors du mutex (6,1 ms sur ce lot). Sinon une lecture du journal, comme avant. |
| Cache | — | aucun. Pas de second GPS, pas de second journal. |

La carte recompose encore à chaque point. Seule la relecture chiffrée est évitée. Ni batterie, ni GPU, ni frame MapLibre n'ont été mesurés.

## Preuve exécutée

JVM, `--dependency-verification=strict`, `--offline` : `RecordedTraceExportTest` 5/5, `MeasuredTraceTest` 9/9, `OutdoorRecordingJournalTest` 8/8. Contre-épreuves du test d'export : vide, un point, isolés, deux points, pause (réimport `GpxImport` : 2 segments, distance inférieure à la moitié de la droite qui joindrait les bouts), saut absent du XML, interruption, noms UTC / Paris / distincts / réexport, caractères réservés, 20 000 points.

## Non exécuté

Pas de SDK Android ici. Non lancés : Robolectric, Compose, `CreateDocument`, biométrie, stockage réel, Galaxy. `OutdoorRecordingJourneyTest` attend désormais `recording-export-refused` et l'absence du bouton pour une sortie terminée sans point : modification de source seulement.

Recette pour Oki1, sans la déclarer faite :

1. Sortie terminée sans deux points admissibles : texte « Aucune ligne GPS exportable », pas de sélecteur.
2. Deux points admissibles : le sélecteur s'ouvre sur `programme-sport-trace-…-UTC-<id>.gpx`.
3. Annulation : « Export annulé », journal inchangé.
4. Refus biométrique : « Action non effectuée : vérification système annulée ou indisponible. », pas de succès.
5. Échec d'écriture : « Écriture interrompue », ne pas garder le fichier.
6. Succès seulement après écriture. Le nombre d'activités du journal sportif ne change pas.
7. Réimport du GPX : la pause reste deux segments, sans droite entre eux.
8. Réexport : le même nom.

## Relais Codex

- Ne pas aplatir les segments mesurés, ne pas assouplir `RouteMath.valid`, ne pas traiter ce GPX comme une activité réalisée.
- Ne pas rouvrir un second plan, un second GPS ou un cache de journal.
- Le fuseau du nom reste UTC tant que le modèle n'en stocke pas. Ne pas inventer l'heure locale du départ.
- Les libellés visibles restent à Claude.
- Intégration sélective depuis cette branche. Ne pas écrire sur #112 ni sur #118.
