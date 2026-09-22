# Cloud — audit, ce qui a été retiré, et l'architecture qui reste

**Cycle 0.39.** L'option Cloud a été auditée ligne par ligne, avec la question de la recette :
qu'est-ce qui est réellement fonctionnel, décoratif, mocké, ou en attente d'un élément
extérieur ?

## Le tableau, sans arrangement

| Composant | État réel |
| --- | --- |
| `AssistantGateway` — portail d'autorisations | **Fonctionnel et testé.** Sépare local, revue, authentification système et cloud ; le consentement santé y est distinct de l'authentification. |
| `CloudBudgetLedger` — registre de dépense | **Fonctionnel et testé.** Plafond, dépense, réservations, règlement, arithmétique protégée contre le débordement. |
| `EncryptedCloudBudgetStore` — persistance | **Fonctionnel.** Fichier chiffré, écriture comparée-puis-posée, sauvegarde de secours. |
| Réservation puis règlement du coût réel | **Fonctionnel et testé.** Une requête sans coût confirmé garde son plafond réservé. |
| **Activation du relais** (`configureCloud`) | **Aucun appelant de production.** Vérifié ce cycle : le seul code qui l'appelle est celui des tests du portail. |
| **Transport, fournisseur, point de terminaison** | **Inexistants.** Aucune ligne, aucun client HTTP, aucune clé. |
| **Réglage du plafond dans l'interface** | **Décoratif — retiré ce cycle.** Voir ci-dessous. |

## Le faux bouton retiré

La carte « Relais Cloud IA facultatif » annonçait qu'aucun fournisseur n'était configuré —
puis offrait quatre boutons de plafond et un champ de saisie. Le montant partait bien dans un
registre chiffré durable, et **rien ne le lisait**. `AssistantGateway.inspect` rend
`CLOUD_DISABLED` pour toute opération cloud tant que `configureCloud` n'a pas été appelé, ce
qui n'arrive jamais : le plafond ne pouvait donc avoir aucun effet, quelle que soit sa valeur.

Régler un nombre que personne ne lit est la définition du faux bouton que trois recettes ont
signalé sous ce nom. Il est remplacé par ce que l'écran devait dire depuis le début : ce qui
est prêt, ce qui manque, et qui peut l'apporter.

## L'invariant, désormais tenu par un contrôle

`tools/check_cloud_activation.py` fait échouer la CI si un appel à `configureCloud` apparaît
dans les sources de production. Ce n'est pas un doublon des garde-fous d'exécution — ceux-ci
restent en place et testés — mais un garde-fou de **structure** : le premier envoi de données
de santé hors de l'appareil doit être une décision visible en revue, pas un appel qui passe
inaperçu au milieu d'un cycle.

Le jour où un relais sera voulu, il faudra retirer ce contrôle délibérément. C'est exactement
le niveau d'attention que mérite ce geste.

## L'architecture qui reste, et à quoi elle servira

Rien n'a été détruit. Les pièces conservées sont celles qu'un transport réutilisera telles
quelles, et elles servent déjà à autre chose :

- **Le portail** est le même pour toute opération sensible, cloud ou non : c'est lui qui
  impose la revue avant écriture et l'authentification système avant suppression ou export.
- **Le registre** est le modèle de toute dépense plafonnée, y compris non cloud.
- **`SyncCore`** (idempotence, reprise, conflits sans destruction) est ce sur quoi une
  synchronisation multi-appareils s'appuierait, et il est complet.

## Ce qu'il faudrait pour une IA cloud optionnelle

1. Un fournisseur, un point de terminaison en `https://` et des identifiants — qui ne peuvent
   pas vivre dans l'application : un secret embarqué dans un APK n'est pas un secret. Il faut
   donc un service intermédiaire de votre côté.
2. Un consentement explicite, distinct pour les données de santé, déjà prévu par le portail.
3. Un transport qui respecte le plafond réservé **avant** d'émettre, déjà prévu par le
   registre.
4. Le retrait délibéré de `check_cloud_activation.py`.

## Ce qu'il faudrait pour une sauvegarde multi-appareils

Le même point 1, plus une clé de chiffrement que vous seul détenez. La sauvegarde chiffrée
locale (`EncryptedBackup`) et `SyncCore` couvrent déjà le reste. C'est ce que dit
`ConnectorRegistry`, entrée « Synchronisation multi-appareils ».

## Règle qui ne bouge pas

Le local hors ligne est le comportement de base. Aucune donnée personnelle ou de santé ne part
vers un service distant sans consentement explicite — et aujourd'hui, aucune ne part du tout.
