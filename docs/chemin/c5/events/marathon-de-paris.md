# Fiche défi — Schneider Electric Marathon de Paris

| Champ | Valeur |
| --- | --- |
| id | `event:marathon_de_paris_2026` |
| archetypesProvisional | `prov:road_marathon` |
| eventStatus | **known_sourced** (règlement A.S.O. 2026) |
| dateVerification | **2026-10-28** |
| provisionalOntology | true |

## Sources

| URL | HTTP | Rôle |
| --- | ---: | --- |
| https://storage-aso.lequipe.fr/ASO/publicEvents_mar/reglement-semp-26-uk-250422.pdf | **200** | Règlement sportif officiel édition 2026 (A.S.O.) — **source retenue** |
| https://www.schneiderelectricparismarathon.com/fr/marathon-engage/infos-faciles-a-comprendre | **500** | Site grand public — **échec de consultation** (Fastly/500) le 2026-10-28 |
| https://www.schneiderelectricparismarathon.com/en/… | **500** | Idem |

## Chiffres sourcés (règlement PDF)

| Grandeur | Valeur | Citation |
| --- | --- | --- |
| Distance | **42,195 km** | « The Event course is 42,195 km long, in accordance with the World Athletics road race regulations. » |
| Édition | 49ᵉ / 12 avril 2026 | En-tête règlement |
| Organisateur | Amaury Sport Organisation (A.S.O.) | |

## Échec documenté (site vitrine)

Le site `schneiderelectricparismarathon.com` a renvoyé HTTP **500** depuis cet environnement le 2026-10-28. Les textes « infos faciles » (distance 42,195 km, date 12 avril 2026) apparaissent dans des index de recherche mais **ne sont pas** repris comme preuve primaire ici faute de page livrée. Preuve retenue = PDF règlement A.S.O.

## Limites

- Détails du tracé / horaires de vague : « posted on the Event's website… at a later date » (règlement) — ne pas inventer cut-offs intermédiaires.  
- Certificat médical / PPS : règles d'inscription à re-lire sur supports A.S.O. à jour.

## Sceau (D-06)

Fiche défi documentaire uniquement. **Aucun sceau technique** n'est attribué par cette fiche. Le sceau d'une ambition citant cet événement se calcule depuis C0 × exigences ; les chiffres d'événement sans source datée restent bloquants.
