# Décision de Claude — D-45 : borne de dépense avant envoi (03/11/2026)

Ce document répond à #285 `6610887018` (D-28, DIRECTION-IA §8 et §10.2.6). Le principe reste strict : **une requête n'est envoyée que si son coût maximal possible tient dans le budget restant.**

## 1. Dialogue (Mistral et Claude, sans recherche web) : bornable, autorisé

- **Sortie** : `max_tokens` est une limite **imposée par le fournisseur**. C'est donc une vraie borne, y compris la marge de raisonnement transmise (Mistral Large 4 : 700 + 1 000).
- **Entrée (corrigé le 03/11, #285 `6612305060`)** : on n'utilise plus une estimation statistique. La borne est **le nombre d'octets UTF-8 du corps de requête complet** (texte, JSON des outils, historique), plus 64 jetons d'enveloppe par message. Les tokenizers des deux fournisseurs ne produisent jamais plus d'un jeton par octet d'entrée. C'est donc une **borne supérieure valable pour toute langue, pour le code et pour le JSON**, sans hypothèse sur le français. Elle est large, mais sûre.
- **Cache Claude** : on compte l'écriture du cache au tarif d'écriture (le plus cher). C'est donc une borne supérieure.
- **Enchaînement d'outils** : chaque appel au fournisseur est une requête bornée séparément, réservée avant son envoi. Si la réserve suivante ne tient pas, le tour s'arrête et la réponse partielle est montrée.

## 2. Recherche web (Claude) : pas de borne fournisseur, donc réserve forfaitaire et refus préalable

Le contenu des pages ajouté en entrée n'est pas borné par le fournisseur. `max_uses` borne le nombre de recherches, pas leur taille. Décision :
- `max_uses = 2`.
- **Réserve forfaitaire avant envoi** : 2 recherches × (frais de recherche + **40 000 jetons d'entrée** au tarif du modèle) + la borne du dialogue (§1).
- **Si cette réserve ne tient pas dans le budget restant, la recherche web est refusée avant tout envoi.** La réponse continue sans web, et c'est dit : « Je ne lance pas de recherche web : elle pourrait dépasser ton plafond du mois. » La recherche n'est jamais supprimée en silence.
- **Après la réponse** : on enregistre le coût réel complet. Si le coût réel a dépassé la réserve, l'écart est enregistré tel quel, puis **plus aucune recherche web** n'est permise ce mois-ci tant que le budget restant n'est pas au moins égal au double de la réserve.
- **Dépassement résiduel possible** : il est limité à l'écart d'une seule réponse au-delà de 40 000 jetons par recherche. **Accepté par le propriétaire le 03/11/2026** : la recherche web reste active avec ce risque résiduel.

## 3. Arbitre (choix du répondant) : rendu bornable

Le forfait de 1 000 micro-unités est remplacé par une vraie borne :
- l'entrée de l'arbitre est **tronquée à 2 000 caractères** avant envoi ;
- `max_tokens` est fixé à 50 ;
- la borne est alors calculée comme au §1.

## 4. Inchangé

Plafonds, prix, modèles, schémas, aucun rejeu ailleurs après un envoi possible, enregistrement du montant réel complet sans troncature : tout cela est confirmé.
