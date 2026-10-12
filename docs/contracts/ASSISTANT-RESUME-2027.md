# Contrat ASSISTANT-RESUME-2027 — revenir dans une conversation

> Branche `claude/v2-specialized-systems`, 2026-10-09. Défaut 0.46 P46-04 (l'Assistant rouvrait au
> mauvais endroit). Règle en Kotlin pur `:experience-2027` (`AssistantResume`, 5 tests) ;
> mécanique de Work inchangée (`AssistantViewportPolicy`, ancre bornée, fenêtre technique 6 h,
> `AssistantViewportStore`, aucun texte de conversation hors du journal chiffré).

## Règle

| Écart depuis le dernier regard | Ouverture |
| --- | --- |
| ≤ 30 min, une lecture en cours | exactement là où l'on lisait |
| même journée, ≤ 6 h | en bas si l'on y était ; sinon la lecture en cours |
| nouvelle journée (date changée, > 2 h) ou > 6 h | **en bas**, prêt à écrire, avec un repère « Jeudi 9 octobre · Dernier échange hier » |

Rien n'est effacé : même fil, même historique. Le repère est une ligne discrète au-dessus du fil
(`assistant-resume-day`), lue par TalkBack.

## Dans l'écran (`AssistantScreen.kt`)

`AssistantResume.plan(lastSeen, now, atBottom, anchor != null)` décide ; la position de Work n'est
rendue au fil que si le plan n'est pas « nouvelle journée ». Changement minimal : le calcul de
l'ancre, le défilement, l'enregistrement et la reprise après pause restent ceux de Work.

## Suite (Work)

- `Plan.contextNoteFr` : phrase de contexte temporel à joindre au modèle à la reprise (« la
  conversation reprend hier… ne présentez pas les messages précédents comme actuels ») — à brancher
  dans la construction du contexte de l'Assistant.
- « Revenir à ma lecture » (`offerReturnToReading`) : bouton à ajouter quand le fil s'ouvre en bas
  alors qu'on lisait plus haut ; demande un point d'entrée de défilement dans `ChatThread`.
- La reprise après une pause **à l'intérieur** de l'écran (ON_RESUME) garde la fenêtre de 6 h de
  Work ; l'aligner sur la même règle de journée.
