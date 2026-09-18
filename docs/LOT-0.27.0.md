# Bêta 0.27 — six lots après recette 0.26

## 1. Échéances françaises

Les formulaires d’objectif course et général affichent et acceptent JJ/MM/AAAA, sans heure obligatoire. Les dates impossibles sont refusées. Les échéances existantes restent stockées en timestamps ; aucun historique n’est réécrit. Le décompte suit les jours calendaires du fuseau local, y compris les changements d’heure.

## 2. Création pour les huit épreuves

Objectifs de course propose un bouton de création nommé pour chaque épreuve. Le menu existant reste utilisable. Une liste commune rassemble tous les objectifs pour éviter qu’un objectif disparaisse simplement parce qu’une autre épreuve est sélectionnée. Le texte périmé « programmes restent à construire » a été retiré.

## 3. Distance libre

Bouton dédié, saisie décimale en kilomètres avec virgule ou point, de 0,1 à 200 km. Puis nom, temps facultatif, priorité, échéance facultative et statut. La distance exacte est conservée, notamment 21,0975 ou 42,195 km. La métrique spécifique conserve la distance sans modifier le format Goal ni le schéma Room.

Les huit tests guidés standardisés restent distincts. Un objectif libre reçoit l’endurance et le soutien ; aucun test standardisé, résultat ni allure spécifique ne sont extrapolés d’une autre distance. Ce n’est pas une préparation exhaustive d’ultra-distance.

## 4. Gestion des objectifs/programmes

Modification, mise en pause, réactivation et suppression avec confirmation. Supprimer un objectif retire ses propositions futures ; séances et résultats enregistrés restent dans le journal. Le journal conserve la correction selon son modèle existant. Une sélection supprimée ne doit pas sélectionner silencieusement un autre objectif au démarrage.

## 5. Parcours programme et échéance

« Définir mes objectifs » et « Modifier mes objectifs de course » ouvrent directement la gestion. Après démarrage, la séance en cours est effectivement affichée. Le programme affiche l’échéance et les jours restants. Dans les trois derniers jours, l’endurance principale est raccourcie de moitié et le spécifique suspendu. Une échéance dépassée invite à modifier, retirer la date ou archiver ; aucune dette ni résultat automatique. Cette règle prudente est un choix produit, pas une périodisation personnalisée complète ni une garantie de performance.

## 6. Diagnostic et contrôle groupé

Le diagnostic explique qu’une analyse Play Protect inachevée n’est pas un verdict et qu’une connexion Internet fonctionnelle ne prouve pas l’aboutissement de l’échange avec Google. Voir PLAY-PROTECT-0.27.md. Contrôles de signature, dépendances, manifeste, APK et chiffrement maintenus. La résolution du service Google exige un nouvel essai sur téléphone ; elle n’est pas déclarée acquise par les tests locaux.

Les résultats de la validation finale figurent dans BILAN.md. Un checkpoint intermédiaire précède la remise ; les archives 0.26 sont préservées.
