# Proposition de transfert — Work intégrateur exclusif

Proposition documentée, pas une nouvelle affectation. Instruction du propriétaire du 11 octobre 2026.
Tous les travaux publiés restent conservés ; aucun fragment moderne non publié n'a été récupéré.
Claude garde son périmètre actuel ; sa disponibilité limitée n'est pas un mandat pour lui ajouter
Santé, Assistant ou des moteurs SPORT/GEO. Un agent absent reste « à désigner ».

| Chantier | État et code conservé | Dépendances | Agent candidat | Contrat de passation et acceptation | Risques / conditions de reprise |
| --- | --- | --- | --- | --- | --- |
| Prescription, progression, objectifs concurrents et enchaînements | Moteur historique Work publié : Engine, Coach, ExerciseProgress, PrescriptionPlanning, RunningPrograms ; extensions lab c38bbfb hors produit, trois blobs fautifs inchangés | Pack versionné, Input, Activity.targets, SetResult.step, TestResult datés | Mistral, propriétaire SPORT | Sources exactes ; sorties numériques/causes/evidence ; boucle prescrit → réalisé → correction → nouvelle prescription sans double comptage ; banc J | 23 violations J à corriger avant décisions/progression ; pas de fusion globale Coach ni schéma parallèle |
| Géographie, recherche mondiale de lieux, itinéraires et index | Topologie Work publiée dans docs/source/platform/OsmTopologyEvidence.kt ; extensions Grok 241a983 en lab | RunningRoute, MapBounds, preuves de praticabilité, GTFS/OSM/GeoNames selon source réelle, index public | Grok, propriétaire GEO/Outdoor | Façade pure bornée et annulable ; identités/geometries stables ; données reçues séparées des déductions ; erreurs typées ; index reprenable après corruption | Work garde MapLibre/GPS/SAF/IO/caches privés et publication ; correctifs CE1–4 qualifiés JVM seulement ; index/manifeste bloqué L : trois violations synthétiques |
| Sémantique et intelligence Santé denses | A–C publiés : domain-model/healtharchive, HealthEpisodeIdentity, HealthIntervalTotals, HealthMetricAggregates, EvidenceQuery ; projections Experience adoptées par Claude | Unités/dates/provenance/révisions/granularités ; HealthJournalSource ; index reconstruisibles | Agent Santé/Data à désigner | Préserver les mesures et identités, aucune somme non vérifiée ni donnée inventée ; corpus synthétique/corrections/import tardif ; contrats SQL maintenus par Work | Acquis terminés à conserver ; pas de transfert au seul motif de disponibilité Claude ; données personnelles/Galaxy non disponibles |
| Assistant : raisonnement contextuel, récupération, prompts et explications | C publié : AssistantTurnOwnership et identité d'inférence ; moteur historique AssistantConversationPrompt, AssistantHealth, AssistantSignals, AssistantTurnPlanner | Consentements, contexte compact daté/sourcé, fil chiffré, traces de réalisation distinctes | Agent Assistant/IA à désigner | Préparer les entrées/sorties et corpus ; questions générales préservées ; écritures confirmées ; réponses tardives annulées ; absence honnête de poids | Work garde Binder/LiteRT, cycle de vie, fichiers de poids/identité, annulation et persistance ; Gemma réel non éprouvé faute de poids retrouvés |
| Décisions explicables pour Experience | Claude CW-ENGINES-001 publié : SportDecisions, DecisionExplainer, LegacyDecisions ; candidats Mistral lus et éprouvés J | Step/phase stable, nombres avec unités, facts et confidence typed | Mistral pour les faits ; Claude pour la présentation | Adaptateur Work une fois les faits complets ; aucune phrase, date ou cause reconstruite arbitrairement ; contrats mutuellement compatibles | Types candidats incompatibles aujourd'hui ; pas de moteur ou pédagogie concurrente Work |
| Pédagogie, gréement et muscles 3D | E/F/G : reports exacts Claude, pipeline natif et parcours testés ; fixture H corrigée I | AnatomyCatalogV2, NativeDrawOps, renderer CPU/GPU, accessibilité | Claude, responsabilité déjà conservée | Work termine le raccord et qualifie natif/performance/cycles ; modèle et langage restent à Claude | H : 72/73 verts ; défaut corrigé/exécuté I ; K natif en cours, aucun ART acquis ; contraste/GPU/TalkBack physique ouverts |

Les changements fonctionnels déjà **terminés** ne sont pas abandonnés ni remis en chantier.
Les nouvelles extensions lourdes attendent leur propriétaire et une reprise explicite.
Le code de raccord, les migrations, les diagnostics et tests de sécurité/cycle de vie restent Work.
Aucun mandat agent nouveau n'est déclaré exécuté par ce document.

## Conditions communes

1. HEAD et fichiers publiés exacts, HANDOFF et critères accessibles ; conserver l'état précédent.
2. API pure/versionnée, absence explicite, cause démontrable, erreur/refus/annulation honnêtes.
3. Pas de réseau, permission, secret, clé ou fournisseur nouvellement autorisé par le transfert.
4. Dépendances et migrations listées ; données confirmées et identités conservées.
5. Reproductions contre Work, tests propriétaires, puis validations Android nécessaires.
6. Adoption d'un lot précis, sans fusion automatique des drafts ; propriété interne maintenue.


## Actualisation M, sans nouvelle affectation

Mistral 4fdfc507 et Grok 6a23db1 ont publié des correctifs des violations J/L : conservation de leurs anciennes preuves, fermeture conditionnée aux contre-épreuves Work sur les nouveaux blobs. Claude M grand texte et projection legacy reportés : 16 JVM verts, Android en qualification. Work garde les services et la persistance ; K apporte neuf cas ART bibliothèque et un lecteur après arrêt forcé verts, la plateforme demeure partielle.

Les extensions Santé/Assistant restent à un agent à désigner ; les corrections de performance de stockage et d'assemblage restent Work. Les dates GPS facultatives de Grok sont une capacité candidate : aucun sidecar importé, aucune collecte ou conservation d'heures nouvelle. Le comportement sans heures doit rester honnête sur ce qui n'est pas observé ; qualification du contrat avant raccord. Claude conserve toutes ses responsabilités actuelles et aucune charge supplémentaire ne lui est imposée.

## Actualisation Q/R/S — 12 octobre 2026

Les six passations ci-dessus restent des propositions ; aucun chantier abandonné ni propriétaire inventé.
SPORT 881530f ferme les anciens contre-exemples J/O, mais deux défauts de digest S bloquent encore
l'adoption des décisions (retour Mistral PR4/6115140265). GEO ebc86ba corrige le confinement des
temporaires ; le nouveau verrou crée un fichier extérieur à partir d'un lien, retour Grok PR3/6115140375.
Le HEAD documentaire suivant 0a588e9 ne change pas ces sources. Ces corrections internes leur reviennent.

Work garde le transport/rendu MapLibre, les permissions, les cycles de vie et la persistance.
Q qualifie service, JNI sans poids, recréation et archives denses sous ART ; R qualifie le report Claude
023b590 par 25 exécutions Robolectric. Les deux cartes restantes sont isolées dans T.
Aucun modèle 3D, langage pédagogique, moteur géographique ou Coach concurrent Work créé.

La sémantique Santé et la récupération/raisonnement Assistant restent à un agent à désigner.
Le coût froid Santé (38,567 s dans la fixture Q) reste une dette mesurée, sans comparaison trompeuse
avec le million de points K (autre corpus). Données privées, Galaxy/GPU/TalkBack et vraie inférence Gemma
restent ouverts. Aucune rétention GPS ou extension de consentement adoptée à partir du contrat lab v8.
