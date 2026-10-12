# N — requalification contrôlée des correctifs J/L

Base Work M `d87c11bffd5074858fe92b449662aa22ebf75c88`, dont le raccord Claude a passé
[33 Robolectric ciblés](M-CI-RESULTS.md) ; modules fonctionnels spécialisés toujours hors sourceSets produit.

Candidats gelés pour le banc : SPORT `4fdfc507456f1790282ae7d38deef9e4769dfd5b`,
lieux `6a23db1b245e9edca48c0ae6d4fc53e3122eb106`.
Les HEAD plus récents `cbd54a72` (course et simulation) et `f8d689dc` (guidage v4)
sont inventoriés ; les trois blobs examinés ici sont inchangés. Aucun de ces nouveaux moteurs n'est adopté.

Snapshots J/L et fixtures Work **conservés sans modification**.
N ajoute des snapshots exacts séparés, les tests multisports jusqu'ici non exécutés par Work,
les tests de sécurité/contre-exemples reçus de Grok, onze vérifications SPORT supplémentaires
et deux écritures temporaires par liens symboliques (sentinelles appartenant uniquement à la fixture).

Les contrôles supplémentaires vérifient les autres occurrences du défaut d'invalidation :
état de réalisation, faits de prescription, direction/création d'objectif, limite de temps,
collision d'identités ; et la conservation d'un plateau comparable après une première distance atypique.
Ils restent à exécuter : l'inspection seule n'annonce aucun nombre de violations nouveau.

Les collecteurs conservent leur statut candidat et ne donnent pas d'acceptation par leur code de sortie.
L'adaptateur Gradle compile les vraies classes Work puis les candidats dans un répertoire temporaire,
sans modifier les sourceSets de l'application. Les JAR Work construits sont distingués des dépendances
externes vérifiées strictement ; trois tests hôte contrôlent notamment le faux nom et le lien extérieur.
Aucune nouvelle dépendance ni permission CI ajoutée, aucun émulateur ou APK dans ce mode.

La campagne N recueille SPORT et lieux indépendamment (--continue) ; toute erreur de banc ou de
compilation reste visible. Aucun résultat de cette campagne n'est annoncé avant sa fin.

Retours d'inspection déjà publiés : Mistral PR4/6112712968 (refus ≠ protection appliquée),
Grok PR3/6112713123 (temporaires non contrôlés). Les contre-épreuves exécutées suivront avec le SHA exact.
