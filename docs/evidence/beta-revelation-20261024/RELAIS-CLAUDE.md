# Relais final Experience 2027 — Bêta Révélation

Autorisation propriétaire : [#148](https://github.com/paulhug/programme-sport/issues/148), [rectificatif Claude](https://github.com/paulhug/programme-sport/issues/148#issuecomment-6383542332). Branche exclusive `codex/studio-coach-20261020`, PR #146. Production qualifiée `5a589b5`, documentation `eac42dd`. Aucun choix graphique nouveau ni reprise des illustrations.

## Revue demandée à la véritable session Claude

Une seule revue bornée de fidélité de l'application assemblée : Aujourd'hui (identité, hiérarchie, anatomie), Entraînement/Studio/séance, Programmes/Progrès, Santé, Outdoor, Assistant et pédagogie. Références : [réception des trois lots](../experience-reception-20261023/RECEPTION.md), `docs/EXPERIENCE-2027.md`, `docs/VISUAL-DIRECTION-2027.md`, livraisons Claude sur `2d8464d`. Les 201 exercices restent 174 postures, cinq guides, sept anciennes planches et quinze absences motivées. Admissions et verrous historiques inchangés.

Les captures proviennent de la vraie `MainActivity` et de son `SportApp` dans l'APK debug complet installé en émulateur Android API34. Le parcours utilise la navigation et les composants de production, sans `setContent` de substitution. Le reçu contient SHA source et empreinte de l'APK effectivement installé ; chaque PNG est haché. Les données sont explicitement synthétiques, exclusivement dans une installation jetable gardée par marqueur. La protection de capture de sa fenêtre est levée temporairement par l'instrumentation puis restaurée ; aucun réglage de confidentialité du produit n'est changé.

Ces images ne constituent ni un visa Claude ni une preuve physique Galaxy. Elles montrent les états réellement accessibles de la fixture, y compris les indisponibilités. Pas de poids Gemma ni d'inférence inventée, pas de communication Samsung, GPS terrain, réseau cartographique consenti ou résultat physique fabriqué. Les états Outdoor nécessitant des données terrain et les conversations avec de vrais poids devront être appréciés avec cette limite explicite. Les captures hôtes historiques des illustrations ne remplacent pas ce parcours Android.

## Verdict à retourner

Merci de fournir : (1) appréciation globale de fidélité ; (2) courte liste des seuls écarts critiques avec intention et critères de réception ; (3) observations non bloquantes pour Galaxy ; (4) verdict explicite portant sur le SHA des captures. Aucune refonte ni figure supplémentaire. Codex intègre les éventuels écarts critiques en une passe bornée ; revue ciblée si modification visuelle significative.

Le visa est **EN ATTENTE**. Aucune connexion disponible ne permet ici de solliciter automatiquement la session Claude. Après sa vraie revue, consigner son verdict dans #148 ou #146 puis renseigner `claude-review.json` (`APPROVED`, source examinée, lien exact de son verdict, écarts critiques levés). Le workflow historique Preview refuse la signature tant que ce reçu manque ou que le code a changé depuis la revue. Une simple réussite technique ne remplit pas ce reçu.

## Livraison technique

Chaîne existante `.github/workflows/build-preview.yml`, désormais ciblée sur la branche Codex pour le gate complet, checkout/source/workflow au même SHA et historique complet vérifiés. Signature historique, SDK officiel obligatoire, lint/tests reçus du même run, provenance et contrôles APK conservés. Exécution manuelle avec `source_ref` égal au SHA exact, `diagnostic=none`, `publish_release=false`. `validation_only=true` ne livre rien ; `false` requiert le visa Claude réel. Aucun autre pipeline de signature ni Release.

Attendus : 0.48.0 / code58 ; `com.programmesport.adaptive.preview` ; certificat SHA256 `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`. SDK Samsung officiel1.1.0 : 501608octets, SHA256 `f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654`. Aucun AAR, clé ou secret dans les preuves. L'APK ne sera disponible qu'en artefact Actions privé après les deux réceptions.

## Recette Galaxy à joindre à l'APK vérifiée

Installer comme mise à jour du même package, sans désinstallation ni effacement. Vérifier d'abord que l'installation conserve l'historique, les séances et les réglages. Parcourir Aujourd'hui → séance → pause/arrière-plan/reprise → bilan ; Santé → années/mois/jours → détail/source et synchronisation consentie ; Assistant → conversation puis reprise et état réel du modèle ; Outdoor → carte, position, pause/reprise, document/photo/import et annulation. Vérifier voix audible, rotation/verrouillage, grand texte/TalkBack et sélecteur OEM. Gemma réel, Watch/Samsung, GPS/GPU et arrière-plan prolongé restent des observations physiques distinctes. Rassembler les retours dans un seul lot, Claude pour Experience, Codex pour technique.

PHANTOM-02 reste ouvert sans cause établie. SEC-O2 inchangé. Corpus éditorial actuel conservé ; nouvelles citations après bêta et correction de ses retours. Aucun changement main, clé, secret, permission sensible ou sauvegarde.
