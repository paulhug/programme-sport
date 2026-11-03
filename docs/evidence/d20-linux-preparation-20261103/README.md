# Préparation D20 Linux — non activée

Base `eaacc6d4`. Outil Python séparant préflight sans variables de signature, inspection du seul certificat public de la clé déjà configurée, assemblage non signé puis signature avec cette même clé.
**Observation réelle du runtime** : aucune configuration de clé disponible, retour readiness 2 ; certificat D20 non vérifié. Aucune APK, signature, clé générée/copiée/exportée, installation, ADB, CI ou workflow activé.
Le workflow Preview attend`df0def04…` tandis que D20 épingle`dd4472cb…`. Les valeurs du secret n'ont pas été consultées ; sa compatibilité D20 n'est donc pas établie. Ne pas déclencher un build cloud sur cette hypothèse.
La règle [D20-ISOLATED-VARIANT, compilation future](../../operations/D20-ISOLATED-VARIANT.md#compilation-future--aucune-clé-à-créer) impose «Ne jamais lire/exporter/copier une clé» et «Ne pas la lancer si elle créerait une clé». L'outil ne copie aucune clé et n'exporte que son certificat PUBLIC pour comparer son empreinte.
`unsigned-d20.init.gradle` désactive la signature D20 dans la DSL et refuse tout graphe comportant une tâche validateSigning avant exécution. Son comportement AGP n'est pas exécuté ici : aucune configuration signante disponible.
Tests ciblés : 11/11 PASS, Python 3 local ; contre-exemples de certificat erroné, source/workflow différents, arbre modifié, sorties périmées et accès à la clé avant préflight. Ce ne sont pas des preuves de signature réelle.
DEX/manifestes/packages/Room 18 réutilisent sans modification`d20_upgrade.Inspector/validate`, avec les anciens APK dont les octets sont épinglés et les contrôles Samsung existants. Le visa final et son gate restent inchangés.
Voie actuellement utile : faire assembler la source D46 figée par l'environnement Windows qui détient DÉJÀ la clé D20 et la paire baseline, selon la recette existante ; aucune demande d'envoyer une clé ou un secret. Le développement D47 continue pendant ce relais.
