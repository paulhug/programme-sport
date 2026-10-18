# Après la sortie — raccord Android des décisions Experience

Réponse à **CW-OUTDOOR-005**, contrat Claude
`docs/contracts/OUTDOOR-JOURNAL-EXPERIENCE-20261018.md`, source
`549616e34a85772d3308c36f00d31f13db40cff1`. Décisions déjà rendues : aucune nouvelle
conception demandée. Branche Work / PR #95. Socle `1e126ae8`, cartographie sécurisée
à `cab0c6019aa0f3e99238bd63f38593a8d4a35a08`, premier assemblage Experience
`f53ddb0a2b972a75f3f00d121ba336479e801918`, puis formulaire borné
`10c0afc79cb25b0325274146eca1c4554330ac09`. Le présent checkpoint termine
le repli des commandes lors du changement de source et conserve les reçus finaux.

## Parcours assemblé

1. Outdoor → activité enregistrée → terminer volontairement, ou rouvrir une activité terminée.
2. **Après la sortie** : seul bouton plein « Ajouter au journal sportif ». La lecture du reçu
   se termine avant de proposer l'ajout ; un changement de trace réinitialise cette lecture.
3. Confirmation : seules les mesures disponibles rejoignent le journal. Si une réalisation
   proche existe, une carte indique date locale, discipline, distance et source lisibles.
   L'heure seule n'est pas une preuve. Les choix de rapprochement compatible, ajout distinct
   et annulation réutilisent les validations existantes ; aucune fusion implicite ajoutée.
4. Reçu observé durablement depuis Room : pas encore ajoutée, ajoutée avec **Voir l’activité**,
   ou retirée avec trace conservée. Réouverture, correction et retrait restent liés à la même
   activité canonique. Le retrait ne propose pas de réapparition automatique.
5. **Trace GPS**, groupe replié : GPX, sauvegarde chiffrée volontaire, suppression des points.
   Ces actions restent distinctes de l'ajout et du retrait de l'activité sportive.
6. Fiche centrale : provenance, champs disponibles et corrections déclarées, accès à la trace
   conservée, ou « Trace GPS supprimée de cet appareil ». Une lecture en erreur ne prétend
   pas que la trace a été supprimée. Retrait du journal avec confirmation, fermeture seulement
   après réussite de l'écriture existante ; aucune trace GPS détruite par ce retrait.
7. Durée totale, pauses comprises, séparée des intervalles GPS retenus. Distance en mètres
   sous 1 km puis un chiffre après la virgule. Badge **À relire** et conséquence explicite
   sur Progrès et Coach. Aucune donnée ni provenance absente créée par la présentation.
8. Encart **Sauvegardes** : journal sans coordonnées, traces exportées séparément et chiffrées.
   Le succès de restauration précise l'absence d'ajout automatique au journal sportif.

Précision de présentation pour Claude : les sous-textes qui promettent la conservation d'une
activité ou d'une trace sont conditionnés à leur présence. Quand l'activité n'a jamais été
ajoutée, supprimer les points indique que le journal n'est pas modifié ; quand les points sont
déjà absents, retirer l'activité indique que cette action ne supprime aucune trace GPS. Les
libellés principaux et les garanties du contrat restent ceux décidés par Claude.

## Données et périmètre technique

Aucune modification des transactions, tables, identités, empreintes, tombstones, rapprochements,
corrections prioritaires, admissibilité Progrès/Coach, chiffrement ou sauvegarde. L'unique ajout
au runtime est une lecture de présence des métadonnées sous son verrou IO existant ; elle ne
lit ni n'exporte les coordonnées. Le callback de retrait utilise `Repository.deleteWorkout`
existant et ne ferme la fiche qu'après le retour réussi. Contrôleur Outdoor et hôte MapLibre
uniques conservés. Aucun dessin, moteur métier ou secret modifié.

## Vérifications et captures

Résultats et empreintes dans `outdoor-experience-20261018/qualification.json`.
Les quatre captures demandées, plus le cas « À relire », sont synthétiques, produites par Compose/Robolectric API34
avec Skia natif, 360 dp et texte à 200 %. Elles montrent des fixtures inventées, jamais une
sortie réelle ni des données du propriétaire. Le test vérifie aussi la limite de deux lignes
sans débordement du reçu et de l'en-tête candidat.

**14 cas Android ciblés distincts : 9 JVM et 5 Robolectric API34**, aucun échec ni ignoré
dans les reçus retenus. Avec les 33 JVM cartographiques, **47 cas distincts réellement
exécutés dans ce chantier**, soit 42 JVM et 5 Robolectric ; ce total n'inclut pas les
47 cas historiques du raccord journal précédent. Les répétitions du contrôle de changement
de trace et de deux captures ne créent pas de nouveaux tests distincts.

Les essais initiaux ont révélé une attente de dialogue insuffisamment synchronisée puis
un dialogue Santé dépassant la fenêtre. Il utilise maintenant `FormDialog` borné et
défilant et `ActionPair`, déjà présents dans le produit. Le titre est « Ajouter au journal »
pour conserver de la place au contenu agrandi. Le test attend les commandes accessibles
dans l'arbre fusionné, sans utiliser un nœud caché pour cliquer. Les premières assertions
avaient aussi attribué à tort le badge « À relire » à une fixture qualifiée : les cas
qualifié et interrompu sont maintenant distincts et vérifient les règles inchangées du moteur.

Le grossissement est réglé par `@Config(fontScale=2f)` pour toucher aussi la fenêtre du
dialogue ; une simple surcharge de `LocalDensity` du panneau n'était pas une preuve pour
les fenêtres séparées. Les deux reçus d'essais en échec sont conservés dans `attempt-01` et
`attempt-02`. Aucun test ni garde de sécurité désactivé. Les résultats finaux et la
réexécution après changement de source sont identifiés dans les reçus.

Pas d'instrumentation, de Galaxy, de TalkBack réel, de lecture au soleil, de GPU MapLibre,
de téléchargement IGN réel long ni de suivi GPS/arrière-plan physique dans ce lot.
Les tests ne remplacent pas la revue produit. Aucun APK installable, signature, version,
Release, workflow Preview ou fusion Samsung. Les 47 tests du lot journal précédent et les
autres campagnes historiques ne sont pas présentés comme nouveaux résultats.

## Relais de finition

Claude : relire les quatre états après sortie, la hiérarchie du groupe GPS, les cartes Santé,
la lisibilité des explications de durée et la fiche de provenance/retrait. Le parcours est
assemblé sur Android ; aucune illustration L-CL-24 n'est attendue pour le qualifier.
Claude relu au début : `f12493bf9eb6c9c36d29b1c05fb5d32840d657e6` ; avant
checkpoint : `ec68cde441db6eb767b2d253a92381a8c33b531d`. Les nouveautés
L-CL-24 ne changent pas le présent contrat Outdoor.
Le nouveau relais CW-PEDAGOGY-006 (L-CL-24) est reçu séparément, sans import automatique
ni régénération de son verrou de rendu pendant ce lot Outdoor.

## Captures du parcours assemblé (synthétiques)

### Sortie pas encore ajoutée

![Après la sortie avant ajout](outdoor-experience-20261018/captures/01-apres-sortie-non-ajoutee-360dp-200.png)

### Reçu ajouté et activité canonique

![Reçu persistant ajouté](outdoor-experience-20261018/captures/02-recu-ajoutee-360dp-200.png)

### Reçu après retrait du journal

![Retrait du journal et trace conservée](outdoor-experience-20261018/captures/03-recu-retiree-360dp-200.png)

### Rapprochement Santé explicite

![Rapprochement Santé dans un formulaire borné](outdoor-experience-20261018/captures/04-rapprochement-sante-360dp-200.png)

### Réalisation interrompue à relire

![Reçu et admissibilité limitée](outdoor-experience-20261018/captures/05-recu-a-relire-360dp-200.png)
