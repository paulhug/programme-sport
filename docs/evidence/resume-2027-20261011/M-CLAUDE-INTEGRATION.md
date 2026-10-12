# M — report sélectif du grand texte et des décisions présentées par Claude

Base Work L `9a11dd6fa1c8f0ce5237d7afd76efc38b6584ba7`.
Candidat Claude `c77522bf974d77082d023e3a4a40779c5135365d`, puis correctif d'invite de recherche `85c1bd99` présent au HEAD `a6a2326ce1470191ca8ff53cc1d2c601983d3831`.
Les deux nouveaux aperçus PNG n'affectent pas le raccord Android.

35 fichiers Claude revus et reportés, quatre documents raccordés et trois tests Android de grand texte ajoutés.
Sept fichiers Android divergeaient : report des seuls changements de Claude sur les blobs Work vérifiés ; conservation des corrections Assistant/Santé/GPS/persistance.
Tous les hunks sont uniques ; Progrès réduit son contexte de deux lignes pour conserver le titre Work, sans supprimer une modification Work.
[Provenance](M-source-receipts.json). Aucune fusion de branche partenaire ni de PR draft.

Grand texte : composants partagés, actions empilées, en-tête de séance défilant à 200 %, 3D, courbes, Santé, Outdoor et bas d'Aujourd'hui.
La présentation des ajustements déjà appliqués utilise LegacyDecisions, avec la date réelle de l'activité d'ancrage ou son absence.
La stabilité du créneau reste une indication, pas un rendez-vous.
Aucun adaptateur global SPORT Mistral ni nouvelle prescription n'est adopté.

[JVM réellement exécuté](M-jvm.json) : cinq modules purs, 77 sources Kotlin, compilation K2 2.4.20/JDK17 ; 16 JUnit verts.
Une première compilation des tests manquait du helper TrainingDemo : helper exact ajouté et seule cette compilation reprise.
Aucune exécution locale Android/Robolectric/ART n'est attribuée à ce banc.

Raccord Android **codé, à qualifier** : trois contre-épreuves 360 dp / police 200 % sur aperçu daté, série réellement validée / fin honnête et commandes 3D ; six suites de parcours existantes accompagnent ce changement de composants partagés.
La campagne distante utilise le workflow interne existant en mode Experience : compilation stricte et Robolectric ciblé, aucun émulateur ni assemblage d'APK demandé dans ce mode, rapports seulement.
Aucun succès de cette campagne n'est annoncé avant ses résultats.

Coupure de terminal après sauvegarde locale des sources, manifests, reçus et fixtures : aucune remise à zéro.
La publication a été reconstituée via l'API à partir des contenus et SHA vérifiés ; les fichiers locaux originaux restent à comparer lorsque l'accès revient.
Le HEAD distant complet, son parent réel et une lease protègent l'histoire ; aucun arbre réduit n'est poussé.

[Résultats natifs K](K-NATIVE-RESULTS.md) conservés en parallèle.
Grok `6a23db1` et Mistral `4fdfc507` annoncent des correctifs des contre-exemples J/L : reçus, non encore requalifiés.
Leurs corrections sont examinées séparément ; leurs annonces ne sont pas des tests Work.
