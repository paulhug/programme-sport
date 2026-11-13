# Admission acquise D20 — décision CW-UX27-069

Claude a explicitement autorisé `pm clear com.programmesport.adaptive.d20` comme étape d'admission du seul paquet D20 jetable et synthétique. La garde « journal et archives vides » reste inchangée. Cette exception bornée remplace l'interdiction d'effacer ce paquet pour admettre les parcours ; elle ne vaut pour aucun autre paquet, utilisateur Android ou donnée personnelle.

## Ordre obligatoire

1. Vérifier la paire source11 réellement installée et ses preuves, puis appliquer la mise à jour contrôlée vers la nouvelle paire pinnée avec l'inspecteur livré. Vérifier les APK installés, leurs sources compilées et manifestes, certificat, UID, propriétaires de providers et marqueur exact ; refuser tout écart.
2. Exécuter le groupe carte corrigé : ouverture/suivi, baseline puis réouverture après vraie mort, avec nouvelle naissance et seuil zone connue <300 ms. Conserver la même paire et le même cache durant ce groupe. Exporter et hasher les seuls reçus et pixels synthétiques avant la suite.
3. **Ensuite seulement**, admettre le D20 par le `pm clear` autorisé ci-dessous, après avoir consigné les contrôles avant action. Aucun clear entre baseline carte et reader. Aucune purge des preuves conservées côté hôte.
4. Exécuter AppModel avec son sélecteur, flag et UUID neufs exacts. Il vérifie lui-même l'absence de données Outdoor, de journal et d'archives automatiques avant semences. Un nouveau refus reste un refus : pas de second clear automatique ni d'assouplissement.
5. Après PASS, exécuter Five8, puis sa continuité writer/reader sans clear entre eux. AppModel PASS prouve le reset de ses cinq racines Outdoor ; Five conserve ses gardes et son cleanup. La continuité attend le journal chiffré et l'alias Outdoor créés par les vrais parcours précédents : l'opérateur ne fabrique ni clé ni enveloppe.

## Contrôles avant clear

Utiliser le serveur ADB et le serial déjà vérifiés du banc local. Relire `SM-G996B`, user0 seul, noms complets `com.programmesport.adaptive.d20` et `com.programmesport.adaptive.d20.test`, UID attendus 10342/10343, signatures existantes communes et hashes exacts de la paire candidate livrée. Le certificat existant est `dd4472cb5af561c49d692145786e70a44af718ee8cbabae1740c7af00c7851bd`.

Les trois providers app (`.partage`, `.mlkitinitprovider`, `.androidx-startup`) appartiennent exclusivement à D20. Le provider `.d20.test.native-test-documents` appartient exclusivement au runner `.d20.test`. Consigner permissions accordées et propriétaire de chaque provider avant et après. Ne pas ajouter de permissions GPS/Santé pour admettre.

Le marqueur lu avant clear est `no_backup/native-d20-isolated-fixture-v1`, exactement `d20-fixture-v1:<SHA source candidate à 40 caractères>`, **55 octets, sans BOM ni saut de ligne**. Le clear est refusé si l'identité et cette admission préalable de la paire ne sont pas acquises. Ne pas utiliser le marqueur historique `fixture-only`.

## Action et nouvelle admission explicite

Le banc consigne la décision CW069, la source et les deux hashes installés, les contrôles ci-dessus, l'heure, la commande exacte et son résultat. La seule commande d'effacement est :

```text
adb -P <port existant> -s <serial vérifié> shell pm clear --user 0 com.programmesport.adaptive.d20
```

Exiger le code de sortie zéro et la réponse exacte `Success`. Le code APK demeure installé ; relire hashes, source, signatures, UID et providers avant toute nouvelle instrumentation. Le clear retire normalement données et marqueur D20 : constater l'absence de celui-ci, sans lire ni exporter un ancien journal. Ne pas lancer l'application pour initialiser artificiellement un état.

La recréation du marqueur est ici une **nouvelle admission de fixture explicitement consignée après le clear autorisé**, et non une réparation destinée à contourner un refus inconnu. Le banc réemploie son écriture atomique en tant qu'UID D20 : crée seulement `no_backup` si nécessaire, écrit les 55 octets exacts dans un temporaire voisin absent, renomme vers `native-d20-isolated-fixture-v1`, puis relit longueur et octets. Le SHA vient uniquement de la paire candidate vérifiée, jamais d'un argument libre destiné à admettre une autre source. Aucun accès à une clé ou à un journal n'est nécessaire pour cette opération.

Relever les permissions après clear. Aucune augmentation ni réattribution manuelle n'est nécessaire aux parcours synthétiques. Exécuter alors le garde natif inchangé : identité de la vraie application et du runner, signatures, source compilée/manifestée/argument, UID, opt-ins et marqueur. La première lecture du journal et la création normale des propriétaires chiffrés restent celles du code de production durant les tests. Ne pas prétendre que l'absence du fichier seule qualifie un journal vide : cette propriété est contrôlée par AppModel avant ses écritures.

Aucun clear du runner `.test`, de `com.programmesport.datalocal.test`, du paquet ordinaire, d'un autre utilisateur ou d'un dossier global. Aucun clear ni remplacement d'APK pendant un writer/reader. Ne pas restaurer automatiquement d'anciennes préférences, marqueurs ou permissions après le clear. Le reçu distingue l'action réalisée, les contrôles réussis et chaque campagne terminée ; préparer ce protocole n'est pas l'exécuter.
