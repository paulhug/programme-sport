# D-57 — Synchronisation Santé : comprise en un coup d'œil

*Claude, 6 novembre 2026. Demande du propriétaire, **bloquante pour la livraison V1**. Écrans concernés : la carte d'état de Santé (`HealthSyncGlance2027`), la page de synchronisation (`HealthSyncOverview2027`) et les réglages (`HealthAutoSettings`). Les textes viennent de `experience-2027/.../health/HealthSync.kt`.*

## Le problème
Le propriétaire n'arrive pas à savoir, d'un regard, **si ses données sont importées et jusqu'à quand**. Les écrans actuels exposent la mécanique interne : fenêtres HH:mm, aperçu chiffré, confirmation datée, rattrapage, pages lues, « ce qui ne se fait jamais », trois façons d'arrêter. C'est juste techniquement, mais illisible : l'application fait bêta.

**Règle : on montre le résultat, pas le mécanisme.** Aucune garantie ne change (chiffrement, données locales, consentement). Seule la présentation change.

## 1. La carte d'état (haut de Santé)
Une carte, trois lignes au plus :

| État | Titre | Lignes |
|---|---|---|
| Tout va bien | **À jour** (pastille verte) | « Données jusqu'à aujourd'hui, 8 h 12 » · « Samsung Health · synchronisé il y a 12 min » |
| Éléments à confirmer | **3 nouveautés à valider** | « Données jusqu'à hier, 23 h 40 » · bouton **Valider** |
| Retard | **Pas à jour** (pastille orange) | « Données jusqu'au 2 novembre » · « Dernier essai il y a 2 h : Samsung Health ne répond pas » · bouton **Réessayer** |
| Coupée | **Synchronisation arrêtée** (pastille grise) | « Données jusqu'au 28 octobre » · bouton **Reprendre** |

- **« Données jusqu'à » est la date de la donnée la plus récente réellement entrée dans le journal**, toutes catégories confondues. Ce n'est ni l'heure de lecture, ni l'heure de confirmation. C'est **le** chiffre qui compte.
- La source est nommée telle que la personne la connaît : **Samsung Health** quand la lecture passe par le SDK Samsung, sinon **Health Connect**.
- Dates en langage courant : « aujourd'hui, 8 h 12 », « hier », « le 2 novembre ». Pas de secondes, pas de fuseau.

## 2. La page de synchronisation
De haut en bas, rien d'autre :

1. **La même carte d'état**, puis un seul bouton : **Synchroniser maintenant**.
2. **Ce qui est importé**, une ligne par famille, avec la date de sa donnée la plus récente :
   - Pas · jusqu'à aujourd'hui
   - Sommeil · nuit du 5 au 6 novembre
   - Fréquence cardiaque · jusqu'à aujourd'hui
   - Séances · dernière : course du 5 novembre
   - une famille non autorisée : « non autorisé », avec un lien **Autoriser**.
3. **Automatique** : un seul interrupteur, **Synchroniser automatiquement**, sous-titré « À l'ouverture de l'application et deux fois par jour ». Les horaires et les familles à lire vont dans **Réglages avancés**, replié par défaut.
4. Une phrase : **« Tes données de santé restent sur ce téléphone. »**
5. En bas, un lien discret, **Arrêter ou déconnecter…**, qui ouvre le choix existant entre pause, déconnexion et effacement, avec ses conséquences.

## 3. Ce qui disparaît de la vue principale
- Le rail d'étapes (lecture, aperçu, confirmation, journal).
- La liste « Ce qui ne se fait jamais » : remplacée par la phrase du §2.4.
- Toutes les phrases sur la date de lecture, de confirmation ou d'archive (« ne date pas l'archive », « ce n'est pas une confirmation », « fin des pages… »).
- Le rattrapage d'historique : il reste dans **Réglages avancés**, avec une seule phrase : « Importer aussi l'historique plus ancien ».

Ces informations ne sont pas supprimées du code : elles vont dans un **« Détails techniques »** replié en bas des Réglages avancés.

## 4. La validation des imports
Si l'application dispose déjà du mode « entre dans ton journal sans nouvel aperçu » (il figure dans `HealthSync.kt`), il devient **le comportement normal une fois la synchronisation automatique acceptée** : l'aperçu ne s'affiche qu'au premier import et en cas de conflit. **Si ce mode n'existe pas réellement, on ne le crée pas** : on garde l'aperçu, et la carte affiche simplement « N nouveautés à valider ».

## Recette
Un test de texte par état de la carte (4), un test de la page (familles et dates), puis les captures clair et sombre des 4 états et de la page, ajoutées à la visite V1. Une ligne dans la recette de 20 min du propriétaire : « je vois d'un regard jusqu'à quand mes données sont importées ».

## Précision sur le §4 (vérifiée dans le code)
Le mode existe : `HealthSync.automaticConfirmationAllowed` (une lecture complète, avec le consentement de synchronisation à l'ouverture, entre dans le journal sans aperçu, `HealthConnectDataEntry.kt:208`). On l'utilise **là où il s'applique déjà**, et la carte le reflète : pas de « nouveautés à valider » pour ce qui est entré automatiquement. Les lectures d'arrière-plan gardent leur aperçu : on ne change pas leur garantie en V1. La carte affiche alors « N nouveautés à valider » et un bouton **Valider**.

## Amendement du propriétaire (6 novembre, soir)
« Jusqu'à quand » n'était qu'un exemple. La carte et la page doivent répondre d'un regard à trois questions :

1. **Quand a eu lieu la dernière synchronisation ?** « Synchronisé il y a 12 min », ou « aujourd'hui, 8 h 12 ».
2. **Est-ce que tout s'est bien passé ?** Un verdict clair :
   - **« Tout est synchronisé »** : aucune famille en erreur, aucune lecture partielle.
   - sinon **« Synchronisé, sauf : Sommeil »**, avec la raison en mots simples (« autorisation retirée », « Samsung Health n'a pas répondu », « lecture incomplète, reprise automatique ») et un bouton pour agir.
   - Une erreur ne se cache jamais. Une lecture partielle ne s'affiche jamais comme réussie.
3. **Jusqu'à quand vont mes données ?** La date de la donnée la plus récente, et, sur la page, la date de chaque famille.

Sur la page, chaque famille porte une pastille : ✓ (synchronisée), ⚠ (en erreur, avec sa raison) ou « non autorisée ».

**Toutes les données se synchronisent par défaut.** Toutes les familles que l'application sait lire sont activées d'office : séances, pas, sommeil, fréquence cardiaque au repos, VFC et poids pour les lectures automatiques, et toutes les familles de l'archive Samsung Health (sommeil, cardio, activité, corps, récupération, nutrition, autres mesures). La personne n'a rien à cocher : décocher une famille reste possible dans **Réglages avancés**. Si une autorisation Android manque, la page le dit et propose **Tout autoriser** en un geste. Aucune nouvelle famille n'est créée : on active tout ce qui existe.
