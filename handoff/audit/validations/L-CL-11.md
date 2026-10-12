# L-CL-11 — verdict Mistral Audit

- Lot : L-CL-11 (R21 première utilisation, D6), `claude/youthful-faraday-jfif52`
- SHA contrôlé : `ae7b4e7ed2cb10b345c3c5121e45428dabf2bad7` (kit v1.7)
- Date des contrôles : 12 octobre 2026
- Verdict : **PRÊT À INTÉGRER, sous conditions** (raccord de persistance à Cursor).

## Tests exécutés par l'audit (indépendants, à `6284765b` qui contient `ae7b4e7`)

| Suite | Tests | Échecs |
| --- | --- | --- |
| `FirstUseTest` (JVM — les 7 scénarios du lot) | 7 | 0 |
| `FirstUse2027JourneyTest` (Robolectric — indication affichée, fermée, recréée) | 5 | 0 |

## Comportements vérifiés (les 8 exigés)

1. **Installation vierge sans données fictives** : `FirstUse.hint()` ne propose une indication que si `applies(facts)` — l'écran ne fabrique aucune donnée ; Santé vide dit le vide (défaut CL-14 corrigé, vérifié au diff `HealthHome.kt`).
2. **Explication de la première séance** : la seule indication justifiée (pourquoi la première séance est une prise de repères) — règle pure `FirstUseRule`, vérifiée.
3. **Indications contextuelles non intrusives** : indication **en ligne** (jamais une surcouche), un titre + deux phrases max, bouton « Compris » cible 48 dp, en-tête TalkBack (`heading()`), le bouton dit ce qu'il ferme — vérifié au code `FirstUseHint2027`.
4. **Persistance des indications fermées** : `closed` filtré dans `hint()` ; la mémoire est une **capacité de l'hôte** : interface `FirstUseMemory` + adaptateur candidat `PreferencesFirstUseMemory` (SharedPreferences) fourni — **le raccord réel de persistance reste à Cursor**, comme la fiche le déclare explicitement.
5. **Disparition des indications devenues inutiles** : `applies(facts)` est réévalué sur les faits (l'indication première séance disparaît après la première séance) — scénario couvert par FirstUseTest.
6. **Jamais pendant une séance** : l'indication vit sur l'écran Aujourd'hui, hors séance — couvert par le Journey.
7. **États Santé réellement vides** : CL-14 corrigé (la phrase ne dépassait pas sa fenêtre de lecture, « sept.. » réparé).
8. **200 %** : cible 48 dp mesurée, texte non coupé — Robolectric (pas de TalkBack parlé, pas de Galaxy).

## Conditions d'intégration (Cursor)

1. Reporter les fichiers du lot + brancher `PreferencesFirstUseMemory` (l'adaptateur candidat est fourni ; le choix du stockage réel appartient à Cursor).
2. Niveau de preuve : JVM + Robolectric. Aucun instrumenté/émulateur/Galaxy.

*Rapport : dépôt éditorial `mistral-audit/registre-2027`, cycle 11.*
