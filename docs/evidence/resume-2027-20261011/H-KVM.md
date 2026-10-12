# H — accès KVM entre deux précontrôles

Parent réel : `d91c66120496055d5eb3c3b2089e47f981c7aa3d`.
Campagne G : [Run 38156734140](https://github.com/paulhug/programme-sport/actions/runs/38156734140),
job `114521147028`, terminé en échec avant compilation.

Le premier précontrôle démarre l'émulateur 37.2.12/API34 avec KVM en 53,993 s.
Le second échoue dans `KVM_CHECK` : le test lecture/écriture de `/dev/kvm` échoue.
Il ne lance pas l'émulateur. La cause de révocation du device n'est pas connue.
Aucun cas JVM/Robolectric 3D ni ART n'a été exécuté par G.
Les 25 tests Python du banc passent dans le runner.

Correction H : reproduire, entre les deux précontrôles, le contrôle et l'ACL déjà autorisés
pour l'utilisateur courant du runner, avant ART. Aucun chmod global, repli TCG ou permission
de l'application. Les trois contrôles CI passent après modification.
La nouvelle campagne doit qualifier le second boot puis le build et les tests réels.

Artifact G original `11708584178`, 3176 octets, ZIP SHA-256 :
`a9d7edfacd36594c7e8b1d39340c67831b8bf6959e1d2b50384f2e29bc37c8bf`.
Ses quatre JSON originaux sont conservés dans [native-G](native-G/).
Le défaut d'ordre arrêt/suppression AVD du code F est démontré sur hôte ; cette campagne
ne permet pas de lui attribuer le fatal F ni de revendiquer une résolution Android.

Aucune APK utilisateur, Release, version, clé, secret, poids Gemma ou dépense nouvelle.
Galaxy physique non testé. Publication différentielle sur l'arbre complet distant, sans force.
