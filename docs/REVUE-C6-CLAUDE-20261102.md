# Revue d'expérience C6 Ambitions — Claude, 02/11/2026

Base relue : `codex/convergence-experience-20261102` (#285), à `c60ea135`, en lisant tous les textes visibles des scènes `experience-2027/…/ambition` et des écrans `app-ui/…/Ambition*2027.kt`.

## Verdict

**Visa accordé avec corrections, à appliquer avant toute APK de jalon.**

Le parcours est juste : phrase → « voici ce que j'ai compris » → exigences et preuves → chemin conditionnel → adoption P4 → placement choisi par la personne. Le fond honore les lois : rien n'est inventé, rien n'est écrit sans validation. La forme pèche sur deux points : l'écran répète ses garanties et parle la langue du moteur.

## 1. Une garantie par écran, pas dix (règle C6-1)

« Aucune séance n'est ajoutée » apparaît environ 12 fois, avec des variantes : « rien n'est adopté », « cette lecture n'enregistre rien », « aucune activité n'est ajoutée par cette lecture ». Répétée, une garantie devient du bruit et inquiète.

**Règle :**
- Chaque écran porte **au plus une** phrase de garantie, placée sous le bouton d'action principal.
- Les autres disparaissent.
- Les tests de garde restent : ils vérifient le comportement, pas la répétition du texte.

| Écran | Seule garantie gardée |
| --- | --- |
| Liste des ambitions | « Rien ne change sans ta validation. » |
| Atelier | « Tes mots restent la référence. Rien n'est adopté sans ta validation. » |
| Page Ambition | « Ces séances sont des propositions, pas des rendez-vous. » |
| Placement | « Rien n'est ajouté au planning avant ta validation. » |
| Révision | « Ton ambition, sa cible et son échéance ne changent pas. » |

## 2. Langue du moteur → langue de la personne (règle C6-2)

Les mots « moteur », « sceau », « couverture », « enveloppe », « comparabilité », « règle explicite », « projet commun » et « document conservé » ne s'affichent pas.

| Texte actuel | Texte à mettre |
| --- | --- |
| « Calculé le … · couverture vérifiée par le moteur » | « Calculé le … » |
| « Référence récente selon la règle explicite du moteur. » / « …historique… » | « Mesure récente. » / « Mesure ancienne, gardée en repère. » |
| « Comparable dans les conditions demandées. » / « Comparabilité non établie. » / « Validité non établie. » / « Conditions différentes. » | « Comparable. » / « Pas sûr que ce soit comparable. » / « Trop ancienne pour compter. » / « Faite dans d'autres conditions. » |
| « Grandeur observée seulement ; aucun niveau de préparation n'est déduit. » | « Mesure notée. Elle ne dit pas ton niveau. » |
| « Le sceau sera celui calculé par le moteur, quand le chemin sera disponible. » / « Le chemin n'est pas encore calculé. » | « Le chemin n'est pas encore prêt. » (une seule) |
| « Ce sceau porte sur le projet commun, pas sur cette seule ambition. » + les 2 variantes de la Page | « Ce verdict vaut pour toutes tes ambitions ensemble. » (une seule) |
| « Couverture du chemin partagé · X » | « Chemin commun · X » |
| « Les méthodes référencées couvrent les exigences de ce chemin. » | « L'app sait préparer tout ce que demande ce chemin. » |
| « La préparation s'appuie sur des méthodes générales ; ses limites restent visibles. » | « Préparation générale : ses limites sont indiquées. » |
| « Sans fiche défi ni méthode spécifique reliée, aucune préparation spécifique supplémentaire n'est annoncée. » | « Pas de préparation spécifique à ce défi : seulement une préparation générale. » |
| « Capacités reconnues dans ta phrase ; aucune fiche défi vérifiée n'est fournie. » | « J'ai reconnu ce que ça demande. Je n'ai pas de fiche pour ce défi précis. » |
| « Capacité à préciser : {id} » | « Capacité à préciser » (jamais l'identifiant) |
| « Jour de l'enveloppe » / « L'enveloppe de cette séance doit être relue… » | « Jour proposé » / « Cette séance a changé : relis-la avant de choisir l'heure. » |
| « {heure} · {décalage} · {utc} UTC » | « {heure} ». Le décalage n'apparaît que dans le cas « heure qui existe deux fois » (changement d'heure), formulé « 2 h 30 (avant le passage à l'heure d'hiver) ». |
| « Fuseau · Europe/Paris » | À masquer quand il s'agit du fuseau du téléphone. |
| « Notes enregistrées de l'ambition · document conservé, pas le planning actuel » / « Le document conservé » / « Les notes enregistrées ne sont jamais relues comme des preuves… » | « Tes notes sur cette ambition ». La 3e phrase est supprimée. |
| « Aucun historique de révision de chemin n'est fourni. La date de modification de l'objectif ne prouve pas une révision du chemin. » | « Pas encore de révision. » |
| « Aucune révision automatique ni progression vers la cible n'est calculée sur cette page. » | Supprimer (c'est déjà la règle). |
| « {statut} : aucune séance n'est présentée comme la prochaine séance active. » | « Ambition {en pause / en entretien} : pas de prochaine séance. » |
| « La lecture n'est pas celle de l'instant demandé ; actualiser… » / « Les faits ont changé depuis cette lecture ; recalculer… » / « L'ambition a changé… » | « Ton journal a changé : je relis. » (+ bouton « Relire ») |
| « Couverture actuelle non relue. » / « Les exigences actuelles ne sont pas encore relues. » / « Les preuves actuelles restent à relire. » | Pendant la lecture : « Lecture de ton journal… ». Pas d'empilement d'états. |
| « Conditionnel · aucune durée de progression calculée » / « Chapitre conditionnel · sans durée de progression mesurée » / « Chapitres conditionnels proposés ; position dans le chapitre non mesurée. » | « Étape proposée, sans durée annoncée. » |
| « Garde de sécurité du Chemin » / « La garde bloque cette proposition. » | « Par sécurité » / « Je ne propose pas ça, par sécurité. » |
| « Reformule ton ambition en respectant les précautions indiquées par la garde. » | « Tu peux reformuler en tenant compte de ces précautions. » |
| « La carte d'action enregistre uniquement l'ambition et les notes de son chemin conditionnel ; aucune séance n'est ajoutée. Cette lecture n'enregistre rien. » | « En validant, tu enregistres l'ambition et son chemin. Aucune séance n'est ajoutée. » |
| « Mesure proposée pour X. … Aucune séance de test n'est créée. » | « Pour savoir où tu en es en X : {test}. » |
| « Budget du jour inconnu : il doit être déclaré avant le placement. » | « Combien de temps as-tu ce jour-là ? » (champ) |
| « Durée estimée · N minutes, selon la prescription reçue. » | « Environ N min. » |
| « Une seule séance, avec sa prescription inchangée. Choisir une heure prépare la carte d'action ; rien n'est encore ajouté au planning. » | Supprimer. La garantie du tableau §1 suffit. |
| « La carte porte sur une seule activité prévue. Les séries, charges, allures et repos de la séance restent inchangés. » | « La séance reste exactement celle proposée. » |
| « Heure de début choisie par toi » / « L'heure reste celle que tu saisis, à la minute près. » | « Heure de début ». La 2e phrase est supprimée. |
| « Document conditionnel : aucune séance n'est commencée ou placée depuis cet aperçu. » | Supprimer (c'est l'aperçu). |
| « Décris les conditions de ta demande, sans modifier une mesure déjà faite. » / « Ces choix décrivent ta demande. Ils ne mesurent pas ta capacité. » | Une seule : « Précise comment tu veux le mesurer. » |
| « Choisi · {protocol.name}, version {v} » / « Protocole et version » | « Choisi · {nom lisible du test} ». La version reste dans la trace. |
| Libellés « budget commun », « le moteur de course », « la bibliothèque de méthodes », « la lecture des preuves » (sources des limites) | « ton temps disponible », « la course », « les méthodes connues », « tes mesures » |

## 3. Ce qui est très bien et reste

« Quelle est ton ambition ? », « Voici ce que j'ai compris. », « C'est ça », « Corriger ma phrase », « Je ne sais pas » / « Le mesurer plutôt », « D'accord, on laisse ça inconnu. Rien n'est deviné. », « Ce que je ne sais pas », « Une voie plus sûre », « Pourquoi je te le demande », « Garder le chemin adopté », « Ce qui changerait ».

## 4. Tests

Les tests qui figent les textes supprimés se mettent à jour. Aucune garde comportementale n'est retirée : l'absence d'écriture reste testée sur la base de données, pas sur la phrase.

---

# Visa C7 dans le Jour et le Fil (`codex/ambition-c7-feed-integration-20261102`, 02/11 midi)

**Accordé avec reformulations.** Mêmes règles que plus haut : C6-1 (une garantie au plus), C6-2 (pas la langue du moteur). Le brief et l'Assistant disent la même chose (phrases de `CheminVoice.revisionFrame`).

| Texte actuel | Texte à mettre |
| --- | --- |
| « Ton chemin a bougé : des restrictions actuelles suspendent les candidates incompatibles. » | « Par sécurité, les séances concernées sont suspendues tant que la douleur est là. » |
| « Ton chemin a bougé : de nouveaux faits justifient une proposition à examiner, sans adoption automatique. » | « Ton chemin pourrait changer : je te propose de le relire. Rien ne bouge sans ta validation. » |
| « La proposition attend une source consultable avant d'apparaître dans le brief. » | Ne pas afficher (état interne : la ligne n'apparaît simplement pas). |
| « La comparaison du chemin est indisponible avec les faits actuels. Aucune conclusion de stabilité n'est affichée. » | « Je ne peux pas relire ce chemin pour l'instant. » |
| « Les décisions enregistrées restent consultables ; l'état actuel du chemin n'a pas pu être vérifié. » | « Tes décisions restent visibles. Je n'ai pas pu relire le chemin. » |
| « Le chemin de cette ambition n'a pas pu être relu. Ouvre sa carte pour vérifier son état. » | « Je n'ai pas pu relire ce chemin. Ouvre l'ambition pour vérifier. » |
| « {date} · décision validée » | « {date} » (la validation est implicite pour une décision) |
| ADOPTED « Document conditionnel adopté après validation. Aucune séance placée. » | « Tu as adopté ce chemin. » |
| REVISED « Nouveau document de chemin adopté après validation. Aucune séance placée ou modifiée. » | « Tu as adopté le chemin révisé. Tes séances prévues n'ont pas bougé. » |
| KEPT « Proposition refusée ; le document adopté est conservé. Les restrictions actuelles restent applicables. » | « Tu as gardé ton chemin. » |
| RECONFIRMED « Contenu inchangé confirmé avec les faits relus. Aucune progression déduite. » | « Tu as relu ton chemin : il reste le même. » |
| Libellé « Même chemin relu » | « Chemin relu » |
| « Cercle creux : décision de chemin, distincte d'une activité sportive. » | « Cercle creux : une décision sur ton chemin. » |

Les libellés « Chemin adopté », « Chemin révisé », « Chemin conservé » et « Décisions du chemin », ainsi que les descriptions d'accessibilité, sont bons.

---

# Contrôle de réception CW040 / CW045 (02/11, après-midi)

- **CW040** (`c6-cw040-presentation`) : appliqué. Les textes moteur relevés ont disparu des écrans C6. ✔
- **CW045** (`ambition-c7-feed-integration`) : appliqué. La phrase « attend une source consultable » est bien masquée (`visibleInFeed = false`). ✔ Les anciens textes C6 encore présents sur cette branche disparaîtront à la fusion avec CW040.
- **Complément (non listé dans ma revue)** : titres de l'écran Révisions (`AmbitionRevisionBinding`), même règle C6-2.

| Texte actuel | Texte à mettre |
| --- | --- |
| « L'ambition est enregistrée ; aucun document de chemin n'a encore été adopté. » | « Tu n'as pas encore adopté de chemin pour cette ambition. » |
| « Le contenu du chemin reste inchangé ; une reconfirmation volontaire avec les faits relus est possible. » | « Ton chemin n'a pas besoin de changer. Tu peux le relire et le confirmer. » |
| « Le chemin adopté est conservé ; aucune nouvelle décision n'est proposée depuis les faits relus. » | « Ton chemin n'a pas besoin de changer : rien de nouveau ne le justifie. » |
| « De nouveaux faits justifient de comparer le chemin adopté à une proposition actuelle. » | « Ton chemin pourrait changer : compare-le à la proposition. Rien ne bouge sans ta validation. » |
| « Une douleur ou restriction active suspend immédiatement les candidates incompatibles. » | « Par sécurité, les séances concernées sont suspendues tant que la douleur est là. » |
| « Le moteur ne fournit pas de révision admissible depuis les références actuelles. » | « Je ne peux pas réviser ce chemin pour l'instant. » |
| « Chemin adopté · document conservé » | « Ton chemin adopté » |
| « Même contenu · contexte actuel à confirmer » | « Même chemin, à confirmer » |
| « Proposition calculée avec les faits actuels » | « Proposition d'après ton journal actuel » |
