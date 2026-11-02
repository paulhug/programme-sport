# B5 — contrat de préparation P4, non activé

Base : assemblage 9e6ee5bbb (choix confirmés CW039 et références existantes).

Le contretest Goal-profil démontre un objectif Coach supplémentaire. Le nouveau writer ne doit donc écrire aucun Goal. Proposition : un événement `ambition_configuration`, payload `AmbitionConfiguration` existant, une seule choice, sans protocole ni référence. `phrase` est le nom choisi pour cette déclaration ; `conditions` contient seulement `scope_id` et les champs fermés D35. Aucun nouveau solveur, aucune mesure.

API Repository envisagée :

- `prepareAmbitionDeclaration(configuration, pack, sourceId: String? = null): AmbitionDeclarationReview`
- `prepareDeleteAmbitionDeclaration(sourceId, pack): AmbitionDeclarationReview`
- `confirmAmbitionDeclaration(review, gateway, permit, pack): ActionReceipt`
- `cancelAmbitionDeclarationReview(review)`

La review expose `entity`, `capability`, `objectFr`, `before`, `after`, `keptFr`, `provenance`, `request`, `changes(zone)`. Les payloads sont figés sérialisés ; getter de configuration redécode une copie. Aucun permis dans le brouillon/backup/saveable. La confirmation consomme identité + permis avant transaction, puis vérifie TTL, catalogue, toutes les têtes P4 et la tête source exacte. Une seule révision source ou tombstone, undo canonique 8 s. Une création sans tête antérieure est enregistrée dans `JournalUndo.created`, comme les autres créations canoniques.

La préparation ne recompose pas le chemin et ne transforme pas cette source en choix actif. Après écriture, la personne doit choisir explicitement sa référence exacte dans l’Atelier puis confirmer séparément l’ambition. Éditer/supprimer la source ne réécrit aucune ancienne configuration : la référence devient périmée avec demande de relecture explicite.

Gestion visible dans l’Atelier existant : liste des déclarations, créer/modifier/supprimer via aperçu P4. Aucun écran de plus, aucun profil caché. Le formulaire propose les types D35 fermés et demande leurs champs ; aucun premier choix ni valeur numérique inventée.

Répartition à cadrer :
- Situation : writer P4/contrôleur/formulaire inline, tests Room et vrai parcours Main.
- Methods : lecture/admission D35 de ce kind en plus des anciennes sources Goal, sans Input global ajouté ; référence entière et pack stricts.
- Composer : empreinte sportive exclut seulement ce metadata kind ; guards P4 bruts le conservent. Aucun assouplissement d’identité sportive.

Contre-épreuves requises : aucune Goal/Activity/Test/séance/dose/priorité Coach créée par la source ; sources ambiguës jamais choisies automatiquement ; référence stale après modification/suppression ; payload mutation après aperçu ; pack/têtes/TTL périmés ; undo ; backup/relecture ; parcours produit créant réellement la première source puis la choisissant volontairement.
