# Réception parcours de source18 et correctif Corps

Source compilée : `d5508548576cb00913c93b6919eb8e530cfc8a35`, arbre
`528d396eae4c7d10b9ca2f5d53329796833b85d1`, debug Samsung activé, D20 désactivé.
Le runtime source18 est resté immuable pendant ces essais. Les logs, XML et
provenances ci-joints sont les sorties brutes ; `files-sha256.json` les identifie.
Les chemins absolus de `journeys-source18-reception.json` désignent leur origine
d'exécution. Les copies conservées se trouvent dans ce dossier, avec les mêmes noms
et sous-dossiers XML.

## Réception intégrée, sans overlay

| Groupe | Résultat |
| --- | --- |
| Progrès moteur, runtime du module experience-2027 | 7/7 PASS, exit0 observé |
| Atelier 4 + parcours Progrès 5 + appelant édition canonique 1, SDK34 | 10/10 PASS, XML/logs complets ; exit processus non capturé après interruption de session |
| Parcours protocole, SDK36 | 1 échec conservé, exit1 : attente du brouillon chiffré à la ligne60 |

Le résultat brut source18 demeure **17 succès / 1 échec**. Aucun des 17 cas verts
n'a été rejoué. La lecture du chemin `EncryptedAmbitionDraftStore.save` mène au
fsync du répertoire par `EncryptedOutingPersistence.importAbsent`. Le probe Java
indépendant réussit le force d'un fichier régulier et échoue à ouvrir le répertoire
Windows avec `AccessDeniedException`. La persistance Android n'a pas été modifiée.

## Protocole : preuve de parcours explicitement bornée

Le commit `86f5b560f28777d10579d57d9f3eff93107e098a` remplace uniquement la
persistance du brouillon de cette fixture par une implémentation mémoire de son
interface. La vraie base Room, sa fermeture/réouverture, la création canonique,
les conditions déclarées, la mise à jour revue et son annulation restent testées.

Après franchissement du blocage initial, l'oracle historique exigeait à tort que
toutes les capacités soient renseignées. La mesure de suspension de 40 secondes
répond à la préhension ; la force de tirage reste inconnue et sans source. Le
dernier test vérifie explicitement les deux faits, sans modifier le moteur.
`protocol-boundary-final18` : **1/1 PASS**, XML/log complet, 22,526 s ; exit
processus non capturé après interruption de session. Les deux étapes rouges de
diagnostic restent jointes.

Cette preuve ne qualifie ni durabilité du brouillon chiffré, ni clé matérielle,
ni mort/reprise du processus Android.

## Corps : une commande de comparaison nommée

Le commit `61c4e61fcce86d361e9f9d222ae099304f6418c8` place le rôle Switch,
l'action et le texte sur la même ligne interactive, de hauteur minimale 48 dp.
Le Switch enfant est visuel et n'expose pas une deuxième action.

- Rouge : échec attendu sur le nom absent du Switch réel source18, exit1.
- Premier essai du correctif : nom, rôle, unicité, cible et texte à 200 % satisfaits,
  puis échec dû à une fixture ne fournissant que des Activity, alors que le Corps
  lit Session.actual. Ce résultat est conservé.
- Final : les deux séances synthétiques accompagnent les activités correspondantes ;
  **1/1 PASS, exit0, 13,841 s**. Le test conserve les contrôles du nom, du rôle,
  de l'action unique, de la cible, de l'absence de débordement à 200 %, de la bascule,
  de la comparaison parlée et de la restauration puis désactivation.

Il s'agit d'une vérification des sémantiques Compose sur hôte, pas d'un visa
TalkBack physique sur S21+ ni d'une nouvelle qualification des calculs sportifs.
