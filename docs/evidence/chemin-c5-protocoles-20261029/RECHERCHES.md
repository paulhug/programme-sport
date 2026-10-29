# Journal des recherches documentaires — protocoles C5 (2026-10-29)

Outil : PubMed E-utilities (`esearch` + `esummary` pour lister, `efetch rettype=abstract` pour les résumés), depuis la machine de travail de l'agent, le 2026-10-29 (heure de Paris).
Textes intégraux : page HTML PMC (`https://pmc.ncbi.nlm.nih.gov/articles/PMCxxxx/`), balises retirées ; seuls des extraits autour des passages cités sont conservés dans `extraits/`. L'API Europe PMC `fullTextXML` a renvoyé HTTP 500 et n'a pas été utilisée.

## srch:hip-split (P1, c5m-02)
- Requêtes « split / straddle / grand écart » croisées avec sport, danse, gymnastique, arts martiaux et reliability / reproducibility / test : résultats majoritairement hors sujet (chirurgie, « split-thickness », etc.).
- Requêtes « hip abduction range of motion » × reliability × goniometer / inclinometer / smartphone : sources retenues Cejudo 2015, Nussbaumer 2010, Prather 2010, Sarac 2022 ; Charlton 2015 non retenu (abduction non confirmée dans le résumé).
- Vus non lus : PMID 27646678 (Tak 2017), 35723587 (McCarthy 2023), 42197970 (Molinaro 2026).
- Résultat : aucune étude de fiabilité d'un test de grand écart facial comme performance technique.

## srch:ascent-field (P2, c5m-05)
- `"vertical kilometer"[tiab] OR "vertical kilometre"[tiab]` → 11 notices (Giovanelli 2016 et 2022, Berzosa 2021, Millet 2025, Finiel 2026 non lu, Bascuas 2023/2024 non lus…).
- `(uphill[tiab] OR graded[tiab]) AND (treadmill test[tiab] OR incremental[tiab]) AND (trail[tiab] OR mountain[tiab]) AND runners[tiab]` → De Waal 2026, Doucende 2022, Schöffl 2021, De Lucas 2022, Scheer 2018…
- `(uphill running[tiab] OR uphill[ti]) AND (reliability[tiab] OR reproducibility[tiab]) AND (test[tiab])` → Ferley 2015 ; deux études de cyclisme hors périmètre.
- `(uphill[tiab] OR hill[tiab]) AND ("time trial"[tiab] OR "field test"[tiab]) AND (running[tiab] OR walking[tiab]) AND (reliab*[tiab] OR reproducib*[tiab] OR "typical error"[tiab])` → une seule notice, hors sujet (ergomètre de ski de fond).
- `"ski mountaineering"[tiab] AND (test[tiab] OR protocol[tiab]) AND (uphill[tiab] OR vertical[tiab])` → Menz 2021 retenu.
- `(stair[tiab] OR stairs[tiab]) AND climb*[tiab] AND test[tiab] AND reliab*[tiab] AND (...)` → populations cliniques ou hors sujet.
- `Vernillo G[au] AND uphill[tiab]`, `Minetti AE[au] AND slopes[tiab]` → Minetti 2002 retenu ; Jeker 2020 retenu.

## srch:hrr-modalities (P3, c5m-08)
- `"heart rate recovery"[tiab] AND (reliability[tiab] OR reproducibility[tiab] OR "typical error"[tiab]) AND (athletes[tiab] OR healthy[tiab] OR trained[tiab])` → Fecchio 2019, Dupuy 2012, Arduini 2011, Lamberts 2011, Bosquet 2008 (Tulumen 2011 et Fecchio 2018 : contexte clinique, non lus, non retenus).
- `Lamberts RP[au] AND (...)` → Lamberts 2024 (texte intégral PMC lu).
- `Buchheit M[au] AND "heart rate recovery"[tiab]` → Le Meur 2017, Buchheit 2014.
- `Buchheit M[au] AND posture[tiab] AND recovery[tiab]` → Buchheit 2009.
- `"heart rate recovery"[tiab] AND (photoplethysmograph*[tiab] OR "chest strap"[tiab] OR wearable[tiab] OR "heart rate monitor"[tiab]) AND (validity[tiab] OR agreement[tiab])` → Bretonneau 2024.
- Aucune source ouverte pour la natation, l'escalade, le combat, l'hyrox ou la marche lestée.
