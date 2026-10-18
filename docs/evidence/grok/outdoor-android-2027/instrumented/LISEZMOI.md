# Runs instrumentés grok-ps34 : étiquetage

| Dossier | Heure (Paris) | `git_head` consigné | Arbre réellement construit | Résultat |
|---|---|---|---|---|
| `run1-avant-correctif/` | 18:39 | 9c2d25af | 9c2d25af plus modifications non commitées (voix), avant le correctif TTS | journal 6/6 ; guidance 1/2 : bogue TTS révélé |
| `run2-apres-correctif/` | 18:5x | 9c2d25af | arbre non commité, contenu ensuite commité en 3d041e5f | guidance 2/2 |
| `run6-vibrations-service/` | 20:05 | **9c257de3** | **arbre sale** : contenu ensuite commité en d9862edf (VIBRATE) | guidance-service 1/1 (vibreur : WARN 3×300 ms, `repeat=-1`, écran éteint) ; guidance 3/3 ; service 1/2 |
| `run7-service-rejeu/` | 20:22 | 9c257de3 | mêmes APK que run6 (`--no-install`) | service 2/2 : l'échec de run6 était un délai sous TCG |
| `run8-701c9b8a/` | 20:35–20:47 | **701c9b8a** (arbre propre, SHA exact) | APK debug `837e7488…`, test `cc15f36d…` | guidance 3/3 ; guidance-service 1/1 ; death-kill lecteur 1/1 ; service 1/2 : `duplicateStart…` « Délai dépassé : phase RECORDING ». Cause : voir « Cause de l’échec `duplicateStart` » (l’hypothèse du verrou d’écran, notée d’abord, est **réfutée**). |
| `run9-f84d47f5/` | 20:51–21:08 | **f84d47f5** (arbre propre) | APK debug `6a2f3ee7…`, test `691b1fde…` | 7/7 réussis. Mais `duplicateStart…` a duré **8 min 13 s**, et l’assertion vibreur acceptait une entrée ancienne de l’historique (20:05) : corrigée au commit suivant. |
| `run10-318cb3ee/` | 21:42–21:55 | **318cb3ee** (arbre propre, SHA exact final) | APK debug `8de76714…`, test `1660ade6…` | **8/8 réussis, EXIT 0** : guidance 3/3, guidance-service 1/1 (vibration WARN créée pendant le test, 21:45:37, écran éteint), service 2/2, death-kill rédacteur tué puis lecteur 1/1. |

Les runs 1 à 7 **ne prouvent pas un SHA exact** : les APK venaient d'un arbre de travail non commité. La preuve au SHA exact est le run final, consigné dans `RECU.md`.

## Cause de l’échec `duplicateStart…` (runs 6 et 8)

Test hérité de la base (`OutdoorLocationServiceDeviceTest`, inchangé par cette branche). Il attend la phase RECORDING au plus 60 s après `ActivityScenario.launch(MainActivity)`.

| Run | Installation | Durée du cas | Résultat |
|---|---|---|---|
| run6, run8 | neuve (le banc désinstalle puis réinstalle : données vides) | 2 min 7 s | échec, délai RECORDING |
| run9 | neuve | 8 min 13 s | réussi de justesse |
| run10 | neuve | 2 min 15 s | réussi |
| run7, `repro-charge` (Gradle en parallèle), `repro-ecran` | existante (`--no-install`) | 1 min 40 s à 2 min | réussis |
| `repro-ecran-eteint-direct` (écran éteint avant le cas) | existante | 45 s | réussi |

Hypothèses **réfutées** par expérience : charge de l’hôte (`repro-charge`), écran éteint ou verrouillé au début du cas (`repro-ecran-eteint-direct`, `isKeyguardShowing=false` sur cette image). Le correctif du verrou en f84d47f5 reste une hygiène utile, pas la cause.

Cause retenue : **premier lancement à froid après installation neuve sous émulation logicielle TCG**. Dans `cause-duplicatestart/run10-logcat-service-extrait.txt` : première image de MainActivity à +24,8 s, puis fil principal saturé environ 2 min (jusqu’à 1201 images sautées d’un coup) ; le START n’arrive au service que 35 s après le début du cas. Selon la saturation, la phase RECORDING dépasse ou non les 60 s du test. Ce n’est pas un défaut de la logique produit : START est bien honoré quand le fil principal se libère.

Non fait : la même mesure sur les APK de la base en installation neuve. La lourdeur du premier lancement est donc observée, mais elle n’est ni attribuée à la base ni à cette branche. Piste de banc, non appliquée : un lancement d’échauffement chronométré après installation.
