# Runs instrumentés grok-ps34 : étiquetage

| Dossier | Heure (Paris) | `git_head` consigné | Arbre réellement construit | Résultat |
|---|---|---|---|---|
| `run1-avant-correctif/` | 18:39 | 9c2d25af | 9c2d25af plus modifications non commitées (voix), avant le correctif TTS | journal 6/6 ; guidance 1/2 : bogue TTS révélé |
| `run2-apres-correctif/` | 18:5x | 9c2d25af | arbre non commité, contenu ensuite commité en 3d041e5f | guidance 2/2 |
| `run6-vibrations-service/` | 20:05 | **9c257de3** | **arbre sale** : contenu ensuite commité en d9862edf (VIBRATE) | guidance-service 1/1 (vibreur : WARN 3×300 ms, `repeat=-1`, écran éteint) ; guidance 3/3 ; service 1/2 |
| `run7-service-rejeu/` | 20:22 | 9c257de3 | mêmes APK que run6 (`--no-install`) | service 2/2 : l'échec de run6 était un délai sous TCG |

Les runs 1 à 7 **ne prouvent pas un SHA exact** : les APK venaient d'un arbre de travail non commité. La preuve au SHA exact est le run final, consigné dans `RECU.md`.
