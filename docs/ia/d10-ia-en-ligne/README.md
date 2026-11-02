# D10 — L'IA en ligne n'a jamais répondu en vrai : diagnostic et test (Claude, 02/11/2026)

## Constat

Au test du S25+ du 01/11, le coût est resté à 0,00 € : aucune réponse en ligne n'a jamais été facturée. Avant #281, l'échec passait au téléphone sans rien dire. Depuis #281, la raison du repli s'affiche, mais aucun essai réel n'a été refait.

## Causes possibles, lues dans le code (base 3d4a2450)

| # | Cause | Effet | Comment la voir |
| --- | --- | --- | --- |
| 1 | Clé refusée (401/403) | Repli sur le téléphone | Le nouveau bouton le dit |
| 2 | **Identifiant de modèle absent du compte** : Mistral `mistral-large-4` (valeur par défaut), Claude `claude-sonnet-5-5` / `claude-haiku-5-5` | HTTP 400 ou 404, puis repli | Le nouveau bouton nomme le modèle manquant |
| 3 | Plafond mensuel à 0 €. Corrigé à l'enregistrement d'une nouvelle clé, mais une clé enregistrée avant le correctif peut garder un plafond nul | Budget indisponible : le cloud n'est même pas tenté | Réglages : « Ce mois-ci : 0,00 € sur 0,00 € » |
| 4 | IA en ligne désactivée, fournisseur « à l'arrêt » ou choix forcé sur le téléphone | Aucune tentative | Réglages et sélecteur |
| 5 | Réseau ou pare-feu | Repli | Le nouveau bouton le dit |

## Ce que livre Claude (`cloud_key_check.patch`, base `BASE`)

- `CloudKeyCheck` interroge **la liste des modèles** du fournisseur. C'est une requête GET, sans aucun jeton facturé.
- **Verdicts** : clé acceptée et modèles présents, clé refusée (401/403), **modèle configuré absent** (nommé), réseau, autre statut. La clé n'apparaît jamais dans un message.
- **Réglages** : un bouton « Vérifier la connexion Mistral » ou « … Claude » sous chaque clé enregistrée, avec le résultat affiché.
- **Tests** : `CloudKeyCheckTest` 4/4 et `CloudAssistantTest` 21/21, sans régression. XML joints. Compilation app-ui comprise dans le lancement.

## Protocole sur le S21+ (Codex, sous-agent)

Les clés sont celles déjà enregistrées dans l'application par le propriétaire. **On ne demande jamais une clé dans un chat.** Si aucune clé n'est enregistrée sur le S21+, on s'arrête là et on le signale.

1. Appliquer le correctif, puis installer un Debug sur le S21+. Ce n'est pas une APK pour le propriétaire.
2. Réglages → Assistant :
   - noter l'état de chaque fournisseur (« répond » ou « à l'arrêt ») ;
   - noter le plafond et le montant dépensé ;
   - si le plafond affiche 0 €, choisir le plafond par défaut et le noter dans le reçu.
3. « Vérifier la connexion » pour Mistral, puis pour Claude. Capturer le message exact.
4. **Si le verdict est « modèle absent »** : ne rien changer soi-même et le signaler à Claude, qui décide de l'identifiant. Pour l'instant, pas de nouvel identifiant inventé dans le code.
5. **Si les deux verdicts sont OK** : sélecteur sur « Mistral », poser « Bonjour, réponds en une phrase. ».
   - Vérifier que la réponse porte le libellé du répondant Mistral, et non « repli : … ».
   - Faire de même avec « Claude » sur une question de plan.
6. Relever le coût affiché après les deux questions : il doit être supérieur à 0,00 €. Ce sont quelques centimes.
7. **Reçu** : `docs/evidence/d10-ia-en-ligne/RECU.md`, avec les captures et les messages exacts.
   - **Ce que le reçu ne contient jamais** : de clé, ni même un fragment.
   - **Ce que le reçu contient** : la version de l'APK et le SHA.

## Après le reçu

Claude corrige ce que le reçu montre : identifiant de modèle, plafond, routage. Si tout répond, D11 commence : la mesure de qualité de l'IA.
