# Run98 — budget global trop court, signature refusée

[Run 40127452417](https://github.com/paulhug/programme-sport/actions/runs/40127452417), source f402ebd82560fbfd304b392ef57046ed1826a13e. Préflight et Android Lint réussis ; signature sautée, aucune APK.

L'observateur coupe à 2880,492 s (48 minutes), code143, cause/interruption command-timeout, firstFailure=null. Le dernier test commence moins d'une seconde avant l'arrêt : ce n'est pas un blocage de cinq minutes. Les événements consignent 4212 terminaisons SUCCESS, aucune FAILURE/SKIPPED, et un test inachevé. Les JUnit finalisés ne couvrent que les huit autres modules : 2517 cas, zéro échec/erreur/ignoré. Aucun gate complet n'est déclaré vert et aucun résultat n'est inventé pour la fin interrompue d'app-ui.

Preuves : artefact tests 12575665460, ZIP SHA256 e267f37b600505e2bd1dc1488a23d17dc60c5a0ea2b1e536760fc576fb01ef4b ; lint 12574356987, ZIP SHA256 143fb40884a15db822482e35b7478a989385519df3bc19a8df293567536421ea, zéro erreur, 55 avertissements et sept hints. Les deux archives ont été téléchargées et vérifiées. Les trois parcours Santé corrigés (correction/réouverture, historique pluriannuel/source, source de la mesure chargée) se terminent SUCCESS dans ce run. Cela ne remplace pas la réception entière.

## Correctif technique borné

Le plafond global de 48 minutes, conservé lors du passage à une collecte complète, n'intégrait pas assez de marge pour compilation et tests avec SDK. Le premier test app-ui commence à 20:16:47,2 UTC ; la commande avait déjà consommé environ 17 min36. app-ui progresse encore après 30 min24 de tests quand le plafond tombe.

Seul le mode full passe à 60 minutes de commande et son job à 70 minutes pour garder une marge de préparation/rapports/nettoyage. La tâche app-ui reste bornée à 40 minutes ; chaque test actif bloqué à 300 secondes, diagnostic à 12 minutes et lint à 48 minutes. Le job de signature, la clé/certificat, le SDK et ses empreintes restent inchangés. Aucun test réécrit, supprimé ou ignoré. Aucun code d'application modifié. Le nouveau SHA exact de l'observateur est épinglé dans le workflow et le reçu technique ; le visa Claude conserve son ancrage57110f14.

Le gate exige toujours zéro échec/erreur/ignoré, neuf modules complets, sortie normale, aucune interruption ni test inachevé et la même source/run/tentative. L'ancienne exécution reste rouge : pas de réutilisation de ses événements partiels pour signer. La candidate au nouveau SHA doit terminer la chaîne historique.
