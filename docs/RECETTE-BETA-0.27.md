# Recette — bêta 0.27.0

## Installation

Exporter une sauvegarde chiffrée et conserver son mot de passe. Installer l’APK par-dessus **Programme Sport · essai 2**, sans désinstaller ni effacer les données. Vérifier 0.27.0/code 35 dans le diagnostic. Play Protect doit rester actif ; une analyse inachevée n’est pas une validation de l’APK.

## Parcours prioritaires

1. Aujourd’hui → Programme de course adaptatif → Définir mes objectifs (ou Modifier mes objectifs de course). Chaque épreuve a son bouton « Nouvel objectif » ; les objectifs existants sont dans « Mes objectifs », plus bas.
2. Créer un objectif 10 km et saisir une échéance JJ/MM/AAAA, par exemple 25/11/2026. Essayer une date impossible puis la corriger. Vérifier après fermeture/réouverture.
3. Créer une distance libre, par exemple 7,5 km ou 21,0975 km, puis le nom, un temps visé facultatif et une échéance. La distance seule ne doit pas créer de performance réalisée.
4. Modifier une échéance ; mettre l’objectif en pause puis le réactiver. Le programme n’utilise que les objectifs actifs/en entretien.
5. Supprimer un objectif de test et confirmer. Il disparaît avec ses propositions futures ; les séances déjà enregistrées restent présentes. Vérifier aussi après export/restauration.
6. Renseigner l’allure facile actuelle dans Profil → Préférences, ouvrir le programme, prévisualiser puis démarrer l’endurance. L’écran de séance en cours doit apparaître. Le réalisé reste saisi séparément.
7. Sur un objectif d’essai, mettre une échéance dans les trois prochains jours : endurance principale réduite et spécifique suspendu. Avec une date passée, réviser la date ou archiver pour reprendre. Ne pas transformer cet essai en faux résultat.
8. Vérifier les acquis : carte corporelle cuisse/adducteurs, saisie des poids, recherche, son Cooper, sauvegarde chiffrée et verrouillage.
9. Consigner le verdict Play Protect du nouvel APK séparément, avec texte exact s’il reste incomplet. Aucun réglage dans l’application ne garantit le délai de Google.

## Portée

Distance libre : endurance et soutien, sans allure spécifique empruntée à une autre épreuve. Il ne s’agit pas encore d’un calendrier complet jusqu’à l’échéance. Aucune dette après repos, refus ou séance manquée.

636 tests applicatifs réussis : 278 moteur, 69 connecteurs et 289 Android locaux ; zéro échec, erreur ou test ignoré.

14 tests d’outils, 22 contrôles du véritable APK, lint zéro erreur et 3 avertissements non bloquants. Compilation complète avec vérification stricte des dépendances en 296.11 s. Audit frais : 124 coordonnées, aucun avis connu renvoyé. Quatre bibliothèques SQLCipher identiques à l’AAR épinglé, licence et alignements ELF/ZIP 16 Kio contrôlés. Les parcours nouveaux tournent sur API 34/36 avec Robolectric ; ce ne sont pas des essais sur téléphone. Captures des formulaires inspectées. La confirmation de suppression est vérifiée par les assertions du parcours ; sa capture Robolectric est tronquée et ne constitue pas une preuve visuelle exploitable.

Sources compilées : `a746f432cd6ab49cf524d63528365fbfbc8ab30830f5f7ebbb68f4411fab9a1c`.

APK 0.27.0 : `1670124975e5eb73710ed2cbe00d093300581b1e7af1172b8f5ace8c38ec061e`.

Le SHA des sources compilées exclut la documentation ; il diffère du SHA du ZIP de remise.
