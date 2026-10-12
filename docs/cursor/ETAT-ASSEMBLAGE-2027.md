# État d'assemblage — branche Cursor

Branche personnelle : `cursor/android-convergence-2027`.
Parent déjà poussé : `b51a5998db864155b4aab536bdaf74df1363c4d8`. Le HEAD courant est le commit qui contient ce fichier.
PR : https://github.com/paulhug/programme-sport/pull/6 , base `chatgpt/samsung-health-android-043`.
Point de livraison des agents : `handoff/experience-2027`, créé à `70eb1c902e159904cadb452edeb364560d7a280b` depuis `main`. Le tip se lit avec `git rev-parse origin/handoff/experience-2027`. Registre : `handoff/REGISTRE-GLOBAL.md`.

Cette branche est la source de l'application en cours d'assemblage. La branche `handoff` ne l'est pas. `main` n'a pas reçu ces commits. Aucune APK et aucune Release ne sortent de ce fichier.

Les paragraphes de `docs/cursor/ASSEMBLAGE-2027.md` antérieurs au 12 octobre 2026 12:40 UTC décrivent des HEAD déjà dépassés (`c3a1217`, `31be421`). L'état courant est ici et dans le registre commun.

## Déjà assemblé

| ID | Quoi | SHA source | SHA sur cette branche | Tests exécutés ici | Limite |
| --- | --- | --- | --- | --- | --- |
| L-WK-01 | Base Work | `66f0d047` | contenue | non rejouée dans cette session | pas de Galaxy, pas de Gemma réel |
| L-CU-01 | Carte, cache, brouillon de course, temporaire, raccourci programme | `37a4adbb` … `58b196c5` | oui | tests des lots `docs/cursor/LOT-*.md` | ne pas les réécrire |
| L-CU-02 | Admission catalogue et port du tirage, écran inchangé | ed `395d849` et `5f205d2` | `1fe7fde2` | 14 Python, port Kotlin, admission, au lot d'alors | le HEAD éditorial `5df238e3` n'est pas admis |
| L-CU-03 | Famille 12 | Claude `c469764d` | `cd806d6f` | JVM 10+5+3 | Robolectric non exécuté. Passage esthétique 1 écrit par Claude dans le kit v1.1. Pas Galaxy |
| L-CU-04 | R10, R11, R12 | Grok `c25aff04`, PR #10 | `b51a5998` | JVM 12+5. Compilation des 10 instrumentés. Rendus 360×200 et sombre | instrumentés non lancés. Revue Claude en attente |

Diagnostic de position : visible seulement si la position et le mode développeur sont actifs. Cible 48 dp. Conservé depuis `c25aff04`.

## En cours d'assemblage

Rien. Les fiches des propriétaires sont sur `handoff/experience-2027` à `06b914c38851fee76a7a322f379aadf2c1b2635d` (PR #12 à #17). Aucune n'est PRÊT À INTÉGRER.

L-CL-08 refuse la validation esthétique de R10, R11 et R12. RV-13 se corrige chez Grok. L-CL-07 (`ListRow`) n'est pas reporté : il n'est pas audité. L-ML-04 et L-GK-08 annoncent des correctifs de SPORT-S-01/02 et GEO-S-01. Les anomalies restent ouvertes. Aucun fichier produit n'est ouvert.

## En attente d'intégration

Liste **Prêt à intégrer** sur `handoff/experience-2027` : vide.

HEAD qui existent et qui ne sont pas autorisés :

| ID | HEAD actuel | Pourquoi il attend |
| --- | --- | --- |
| L-ML-03 | lab `1dcf7cdc` | l'audit bloque `325a322`. Le delta n'est pas réaudité |
| L-GK-02 | lab `bb26a071` | l'audit a vu `31be421`, avec MA4-01 à verrouiller. Le commit qui l'annonce n'est pas réaudité |
| L-GK-05 | ed `5df238e3` | delta MA-09 après `395d849` |
| L-CL-04 | app `d254d001` | kit v1.3, R17, D1, D3, D6, D7. Non audité |

## Bloqué

| ID | Sujet | Responsable |
| --- | --- | --- |
| L-ML-01 | SPORT-S-01, SPORT-S-02 dans le digest | Mistral Lab |
| L-ML-02 | extension `ee643336`, suite prise par le durcissement | Mistral Lab |
| L-GK-01 | GEO-S-01 et localisation instrumentée rouge, `0a588e9` | Grok |
| L-GK-04 | PR #9 fermée, mauvaise base | personne. Ne pas rouvrir |
| SEC-O2 | purge contre résurrection par export | propriétaire |
| G46-MAP-01, 02, 05 | carte et position, non clos sur Galaxy | Grok / recette |
| AI-01 | inférence Gemma réelle non prouvée | propriétaire, puis Cursor |
| P46-02 à P46-10 | retours bêta dans `KNOWN_ISSUES.md` | selon la ligne |
| MA4-04 | 10 instrumentés Outdoor non lancés | Cursor, quand un émulateur démarre |

GEO-S-01 n'est pas retiré. Texte : `docs/evidence/resume-2027-20261011/S-CI-RESULTS.md`.

## Ce qui a été testé

| Niveau | Quoi | Résultat |
| --- | --- | --- |
| Compilation Android des tests | `:app-ui:compileDebugAndroidTestKotlin`, SDK hors dépôt, vérification stricte | succès, lot R10–R12 |
| JVM | `Family12Test` 10, `PedagogyTest` 5, `content` 3, `OutdoorPlanningTest` 12, `OutdoorPlanningBindingTest` 5 | 0 échec |
| Robolectric | famille 12 et instrumentés Outdoor | non exécuté par Cursor. L'audit a rejoué 110 Robolectric Outdoor sur `c25aff04` |
| Instrumentation lancée | les 10 tests Outdoor | non lancée. `emulator-5554` hors ligne, `boot_completed` absent |
| Banc desktop | 10 PNG clairs et 10 PNG sombres, 360 dp × 200 % | produits. Ce n'est pas un téléphone |
| Galaxy | — | aucune exécution sur cette branche |

## Reprise après interruption

1. `git fetch origin cursor/android-convergence-2027 handoff/experience-2027`
2. Lire ce fichier, puis `handoff/REGISTRE-GLOBAL.md` sur l'autre branche.
3. N'intégrer que les lignes devenues **Prêt à intégrer** depuis la dernière lecture.
4. Après coup, mettre à jour ce fichier et le registre commun, avec le même statut.
