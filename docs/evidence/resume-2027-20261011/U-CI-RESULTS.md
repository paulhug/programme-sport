# U — clôture de la qualification native ciblée

Run [38186049124](https://github.com/paulhug/programme-sport/actions/runs/38186049124), source exacte
`cb3cb9124aee0dfdcd4f32b741fc04a41e399c4a`.
Compilation application/fixtures stricte réussie. Aucun test JVM/Robolectric rejoué dans U ;
les six JVM T restent acquis.

## Deux cas ART réellement exécutés

| Cas | Résultat | Durée | Dernière phase |
| --- | --- | ---: | --- |
| Raster : annulation, caméra, réactivation, pixels | Réussi | 46,217 s | RASTER_PIXELS_VISIBLE |
| Position : projection, repère, caméra interrompue, reprise | Réussi | 39,106 s | MAP_RESUMED_POSITION |

La reprise de transport se termine par de vrais pixels raster synthétiques dans une image SDK.
Le repère est interrogé par `queryRenderedFeatures`, la projection fait un aller-retour et la caméra
suit les observations Android de test cohérentes après interruption et reprise.
Pas de callback direct au contrôleur, de fausse horloge ou d'assouplissement de fraîcheur.
La correction de la fixture ne permet pas d'attribuer rétroactivement l'échec Q à un défaut produit précis.

Runtime : Android API34 x86_64, KVM, graphique logiciel, vrai SDK MapLibre/JNI.
Aucun serveur IGN réel, GPS satellite, débit/réseau réel, GPU Galaxy/One UI ou appareil physique.
Le transport T est désormais qualifié JVM puis ART sur ce chemin synthétique.

## Provisioning et limites

Préflight 56,210 s ; boot ART 59,078 s. Le SDK créait une configuration userdata de **800 Mio**
(valeur réellement mesurée dans U), remplacée explicitement par **2 Gio** ; image initiale1Mio.
Il serait faux d'affirmer que le runner utilisait6Gio à partir des seules contre-épreuves hôte.
Le drapeau système ambigu est supprimé, TMPDIR/path possédés et garde6Gio maintenus.

Après préflight :8764801024octets libres contre8766189568avant, dossier possédé supprimé.
Après ART :6083280896octets libres contre8398143488avant, malgré suppression du dossier.
Cette variation résiduelle d'espace n'est pas attribuée ; ne pas qualifier tout le nettoyage du runner
comme résolu, ni rejouer un boot inutile pour obtenir une couleur. Les deux tests et leurs reçus sont complets.

## Acquis consolidés, sans faux gate unique

Les six frontières initialement ouvertes sont maintenant qualifiées **sur deux snapshots** :
quatre cas et le lecteur après arrêt forcé dans Q (`0d7369e`), deux cartes dans U (`cb3cb912`).
K acquis reste conservé, sans replay. Les25exécutions Robolectric R et6JVM T sont distinctes de cet ART.
Ce n'est ni une suite globale exécutée au dernier HEAD ni une validation physique.

Artefact11719628160 :89020octets,15fichiers, SHA256
`edcb92b467038187f1941bf129b2cbf9be2a4a0a79621d88519880c76a2cf8af`
vérifié après téléchargement ; originaux native-U archivés.
Aucune APK utilisateur, signature Preview, nouvelle clé/version/permission/poids ou Release.

Suite accessible : correctifs propriétaires S puis raccords acceptables. Les moteurs restent non adoptés ;
géographie/praticabilité produit, archive privée, Gemma réel, Galaxy/GPU/TalkBack et SEC-O2 restent ouverts.
