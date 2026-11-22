# Revue de Claude — visite finale S21+ (Preview CI110, `833e8abf`)

*7 novembre 2026. 25 écrans, les 4 états de la carte Santé (D-57), la fin de sortie (D-58 §6) et le menu de l'orbe, sur le S21+.*

## Verdict : le cap est franchi, 4 corrections avant l'APK du propriétaire
Jour, Fil, Chapitres, Entraîner, Fiches, Lexique, Matériel, Ambitions, le rideau de la carte, la fin de sortie (Continuer / Terminer / Supprimer), le bilan de séance (noms français), l'Assistant (« Calcul local ») et les états de synchronisation sont **au niveau d'une application livrée**. D-57 et D-58 sont appliquées.

## Bloquant V1 (4)
1. **Menu de l'orbe : libellés qui se chevauchent** (« Dou », « Revue de sem », « Nouvelle a… »). Chaque libellé doit être entier et lisible, sans recouvrement, en clair, en sombre et en grand texte. Raccourcir : « Douleur », « Ma semaine », « Ambition ». « Revue de semaine » devient « Ma semaine », comme sur Jour.
2. **Panneau de sortie pendant l'enregistrement** (Outdoor, en direct) : il garde le ton technique (« Distance mesurée : données insuffisantes », « Aucun itinéraire prévu : seules les mesures réellement enregistrées sont conservées », « Sortie libre / Enregistrement en cours / Distance indisponible / Temps en déplacement indisponible », « La trace aura un trou : rien n'est mesuré tant qu'il ne revient pas »). En direct, on voit **le chronomètre en grand, la distance (ou « Recherche du GPS… »), l'allure**, puis **Pause** et **Terminer**, au-dessus de la barre système (corrigé par `10a2c64d`, à confirmer). Si le GPS est perdu, une seule ligne : « GPS perdu · la distance reprendra avec le signal ».
3. **Santé, « toutes les données »** : la lecture manuelle avec les 40 familles échoue en bloc (« La lecture n'a pas abouti. Vérifie les dates et les autorisations. »), alors qu'elle réussit avec 6. **Une famille qui échoue ne fait jamais échouer les autres** : elle est lue à part et la carte affiche « Synchronisé, sauf : … » avec sa raison (D-57). Trouver la ou les familles fautives sur le S21+, sans réduire la sélection par défaut.
4. **Santé, textes encore techniques** :
   - « ✓ aucune donnée enregistrée » : une coche sans donnée se lit comme une réussite. Écrire « Pas de donnée pour l'instant », sans coche.
   - Carte « Pas à jour » : la liste « Activités sportives : non autorisé ; Poids : non autorisé ; … » devient **« Autorisations manquantes »** avec le bouton **Tout autoriser**. Le détail reste dans la liste en dessous.
   - « HRV RMSSD » devient **« Variabilité cardiaque »** ; « Sommeil et stades » devient **« Sommeil »** ; « depuis le 4 oct.. » perd son point en trop.

## À corriger si c'est rapide, sinon V2
- Corps : « Ton corps s'allumera… » apparaît deux fois (en haut et en bas) ; n'en garder qu'une. La rangée « Sollicitation / Charges / Mobilité / D… » est coupée : fondu sur le bord, comme ailleurs.
- Galerie : « 0 œuvre, chacune dessinée par une séance réelle » devient « Ta galerie se remplira avec tes séances. »
- Chapitres : retirer « Rien n'est inventé pour remplir la page. »
- Records : « Un record bat toutes les valeurs antérieures… » devient « Un record bat tout ce qui le précède. »

## Ensuite
Une Preview avec ces corrections, une vérification sur l'émulateur (orbe, sortie en direct, lecture Santé complète), **sans nouvelle visite complète**, puis l'APK du propriétaire pour le S25+.
