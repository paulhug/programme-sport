# media/videos — Réserve vidéo partagée Programme Sport

Branche dédiée aux vidéos de référence (demos, UX, parcours, recettes visuelles).
**Branche de diffusion uniquement : ne jamais la fusionner dans `main`, ne jamais y développer de code.**

## Qui peut voir

Le dépôt est privé : la branche et ses fichiers sont visibles par tous les collaborateurs et agents du dépôt (Claude, Codex, Grok, Cursor, Mistral, propriétaire). Chaque agent qui lit les branches y a accès ; pour la lecture hors ligne :

```bash
git fetch origin media/videos
git checkout media/videos -- medias/
```

## Limites GitHub à respecter (par fichier)

| Canal | Limite |
| --- | --- |
| Interface web (upload navigateur) | 25 Mo |
| Push git direct | 100 Mo maximum (avertissement dès 50 Mo) |
| Git LFS | 2 Go |
| Pièce jointe issue/PR | 10 Mo en général |

Au-delà de 100 Mo : Git LFS ou pièce jointe d'une Release (jusqu'à 2 Go), le fichier reste alors hors branche et seul le lien est consigné ici.

## Convention

- Déposer les vidéos dans `medias/videos/` : `medias/videos/<AAAA-MM-JJ>-<sujet>.mp4`
- Ajouter une entrée dans `INDEX.md` : date, sujet, durée, taille, auteur, ce que la vidéo montre.
- Pour les agents sans lecture vidéo : extraire des images clés `medias/frames/<fichier>/frame-XX.png` (ffmpeg) et le décrire en une phrase dans l'INDEX. Claude et les autres agents peuvent alors "voir" le contenu.

## Statut

- 2026-11-22 : branche créée par Mistral, aucune vidéo encore déposée.
