# Journal de consultation C5 — sources réellement ouvertes

Fuseau : **Europe/Paris**. Date de consultation unique pour ce lot : **2026-10-28**.
Aucun `dateVerification` n'est antérieur à cette consultation. Aucune date inventée.

| URL | HTTP | Outil | Notes |
| --- | ---: | --- | --- |
| https://www.grandraid-reunion.com/fr/les-courses/la-diagonale-des-fous | 200 | WebFetch + curl | Page officielle Diagonale 2026 |
| https://storage-aso.lequipe.fr/ASO/publicEvents_mar/reglement-semp-26-uk-250422.pdf | 200 | curl + pdftotext | Règlement officiel A.S.O. Marathon de Paris 2026 |
| https://www.schneiderelectricparismarathon.com/fr/marathon-engage/infos-faciles-a-comprendre | **500** | curl | Site grand public ASO — échec Fastly/500 ; chiffres pris du règlement PDF |
| https://www.schneiderelectricparismarathon.com/en/a-marathon-with-values/easy-to-understand-information | **500** | curl | Idem |
| https://www.schneiderelectricparismarathon.com/en/event/presentation | **500** | curl | Idem |
| https://ironman.com/stories/intro-triathlon/ironman-distances-explained-how-pick-your-perfect-race | 200 | curl | Distances IRONMAN / 70.3 |
| https://www.ironman.com/ | 200 | curl (recherche) | Accueil distances |
| https://hyrox.com/rulebook/ | 200 | curl | Index rulebooks |
| https://hyroxfinland.com/wp-content/uploads/2026/09/2627_HYROX_RulebookSingles_EN_15092026-v2.pdf | 200 | curl + pdftotext | Rulebook Singles 26/27 |
| https://pmc.ncbi.nlm.nih.gov/articles/PMC12305623/ | 200 | curl | Delphi stretching / ROM |
| https://pubmed.ncbi.nlm.nih.gov/20309785/ | 200 (page) / esummary+efetch 200 | curl + NCBI E-utilities | **Sainz de Baranda & Ayala 2010 Int J Sports Med** (corrigé : pas Decoster). Consultation 2026-10-28 17:59–18:00 Europe/Paris |
| https://pmc.ncbi.nlm.nih.gov/articles/PMC11129977/ | 200 | curl | Downhill / dommages musculaires |
| https://pubmed.ncbi.nlm.nih.gov/34098176/ | 200 | curl | Repeated bout downhill |
| https://pubmed.ncbi.nlm.nih.gov/26888648/ | 200 | curl | Meta HRR / statut d'entraînement |
| https://pubmed.ncbi.nlm.nih.gov/23538293/ | 200 | curl | Uphill interval training |
| https://pmc.ncbi.nlm.nih.gov/articles/PMC11989159/ | 200 | curl | Concurrent training body composition |
| https://www.dhmjournal.com/images/ImmediateRelease/Valdivia-Valdivia_ProlongedSyncope_2020-116(766).pdf | 200 | curl | Syncope apnée sèche non supervisée |
| https://pmc.ncbi.nlm.nih.gov/articles/PMC10363065/ | (index) | WebSearch | Hyperventilation / apnées — à croiser ; fiche apnée cite aussi AIDA guidelines via recherche |

## Complément CW-UX27-012 (qualification documentaire)

| URL / outil | HTTP | Notes |
| --- | ---: | --- |
| NCBI esummary/efetch PMID 20309785 | 200 | Correction bibliographique hip-rom |
| NCBI esummary PMID 26616184, 32077066, 30943823 | 200 | ultra-endurance.md — Hoffman / Costa |
| NCBI esummary PMID 24144531 | 200 | high-expenditure — Weston HIIT meta |
| pubmed.ncbi.nlm.nih.gov HTML | 403/captcha via WebFetch ; curl partiel | E-utilities utilisés comme source de vérité |

Date complément : **2026-10-28 ~18:00 Europe/Paris**.
