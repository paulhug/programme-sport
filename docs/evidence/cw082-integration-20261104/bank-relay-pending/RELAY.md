# Prochaine campagne CW080 — carte seule, NON GO

Le SHA et l’arbre futurs restent PENDING : aucune exécution avant qualification root, remplacement des pins et empreinte du fichier collecteur depuis cette source exacte, puis GO explicite. Le helper refuse dès son chargement le statut actuel. Aucun résultat physique amélioré n’est anticipé.

Départ installé reçu : paire83415, app197303094octets SHA256 `8f4fda68fc184ec8ee94ab6982e085d75d941ad750e06a081e86a3e67037555c`, AndroidTest4530001octets SHA256 `7dbc68caa19eb92ad98d17e591580c45c3f71916d11efba8b30b9e515c5524ed`, certificat historique `dd4472cb5af561c49d692145786e70a44af718ee8cbabae1740c7af00c7851bd`. Source `83415aad58f67e2031fcca7975827b9fa2c6917f`, arbre `858d53f3eeaa1a760fe49f8e209efafb61326e15`. Le banc rapporte installation, Room18, UID, permissions, autorités, même provider documentaire D20 et marqueur préservés [PR285/6633950724](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6633950724). L’admission exacte9e paire est préparée séparément,300tests Python reçus ; le préflight futur doit lire les vrais fichiers, signature/source/manifeste/Room/provider/marqueur restent obligatoires.

La correction de fixture `e13aa760`, complétée par les diagnostics bornés `f9c53583`, retire `waitForIdleSync` après l’origine chronométrée pour éviter d’y retarder la première demande PixelCopy. Cela n’est pas une preuve de rapidité. Aucun seuil1000ms/300ms/10secondes, témoin géographique visible ou horloge incluant lookup de clé et lecture/déchiffrement n’est modifié. La source834 a réellement échoué à1088ms pour sa première demande ; son reader n’a pas été exécuté.

## Ordre — exactement deux JUnit

1. `com.programmesport.adaptive.NativeMapDynamicPerformanceDeviceTest#coldProcessReopenBaselineWithPixels`.
2. `com.programmesport.adaptive.NativeMapDynamicPerformanceDeviceTest#reopenAfterActualProcessDeathWithPixels`.

Après GO et admission de la future paire seulement, charger le helper avec les chemins opérateur existants :

```powershell
. .\collect-map-only.ps1 -Adb $Adb -OutputDirectory $FreshOutputDirectory
Invoke-Cw080Target 'map-baseline'
# Lire le terminal original ; conserver tout FAIL. Pas de && ni de condition writer-PASS.
Invoke-Cw080IndependentMapReader
```

Le deuxième appel est indépendant d’un échec de performance froid si le writer a néanmoins publié une baseline valide avec fenêtre complète10s et fond géographique visible. Si cette baseline n’existe pas, est partielle, neutre ou étrangère, le helper refuse le reader : NON EXÉCUTÉ, jamais PASS. Ne pas fabriquer de fichier ni réutiliser la baseline834 ou une baseline précédente. L’échec froid reste échec même si le reader réussit.

Même nouveau run unique et même source qualifiée pour les deux méthodes. Pose publique nominale latitude45.0007, longitude6.0014, zoom14.25, cap37°, inclinaison0 ; les cinq valeurs réellement confirmées sont sauvegardées chiffrées et restaurées exactement. Aucun retour à l’ancien zoom15 nord. Le helper vérifie contrat/contexte chiffré, cinq nombres finis et proximité stricte de la pose publique avant le force-stop du seul paquet D20, après terminal writer. Aucun clear, réinstallation intermédiaire ou purge des caches.

Le reader natif contrôle PID distinct, naissance de processus postérieure, source/run, dimensions et même ROI, pixels et éléments géographiques. Son horloge inclut lookup de clé existante et lecture/déchiffrement avant le premier MapView, sans préchauffage ; seuil strict inférieur300ms. Aucun alias nouveau, aucune baisse du contrat, aucun all-neutral admis. Conserver journaux instrumentations originaux, baseline, données chiffrées et captures avec empreintes ; aucun PASS déduit du seul code de sortie ADB ni de statistiques réseau.

C18 est acquis sur834 :163,4ms pour10000activités,430rapports,0perte et nettoyage complet ; ne pas le rejouer. Aucun P4, suivi, C14, KeyInfo,32captures ou CW081 ici. La recette CW0818+2 est ultérieure et distincte, sans modification du pin834 actuel tant que la nouvelle source n’est pas qualifiée. Aucun visa esthétique ou FPS physique n’est déduit.
