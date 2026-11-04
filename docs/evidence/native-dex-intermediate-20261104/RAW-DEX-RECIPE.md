# Matériel de réception des futurs DEX réels

Aucune exécution D8/Gradle, aucun paquet, signature, clé ou appareil dans ce lot. Outils locaux réellement disponibles :

- `tools/check_samsung_recipe_apk.py::class_definitions` : parseur de définitions DEX déjà utilisé par l'admission.
- `/workspace/sport-sdk/android-sdk/build-tools/36.0.0/dexdump` : SDK officiel présent ; `-c` vérifie la somme, `-a -d -f` sort annotations, code et en-têtes directement depuis un DEX. Aucun `-i` ni `-j` contournant la vérification.
- Les sept classes requises et quatre sélecteurs viennent de l'outil central `verify-d20-keystore-v2-artifact.py`, sans duplication des constantes.

Après D8 réellement exécuté par root et gel des sorties, fournir explicitement **tous les DEX du jeu de sorties choisi**. Ne pas mêler versions, variante debug/D20, archives D8 par classe et fusion de ces mêmes classes : les définitions dupliquées seront refusées.

```sh
python3 /tmp/d8-task-inventory/inspect-native-dex.py \
  --repository /workspace/reception-guard \
  --dexdump /workspace/sport-sdk/android-sdk/build-tools/36.0.0/dexdump \
  --source SHA40_ATTENDU \
  --dex /sortie/reelle/classes.dex --dex /sortie/reelle/classes2.dex \
  --output /tmp/reception-dex-neuve
```

Les noms de fichiers ci-dessus sont des **exemples de chemins**, pas des artefacts acquis. Les intermédiaires D8 par classe peuvent aussi être fournis comme DEX réels. Le SHA source est un contexte attendu, **pas une source authentifiée par cette inspection**. L'outil refuse les entrées absentes/non DEX, bornées à 256 Mio chacune, les références de noms sans définition et les définitions requises absentes/dupliquées ; le SDK doit vérifier chaque entrée. Il conserve les SHA d'entrée et vérifie leur stabilité en fin de lecture. Il ne modifie pas les entrées et ne fabrique ni APK ni ZIP de substitution.

`material_complete=true` signifie uniquement : les sept définitions nécessaires ont été trouvées une fois dans ce jeu explicite et leur désassemblage SDK a été collecté. Code 0 n'est **jamais** une admission. Les quatre sélecteurs sont une liste **à relire**, pas un résultat automatique de validation des méthodes. `selector_policies_verified`, `full_output_set_authenticated`, `apk_admission`, `certificate_verified`, `source_authenticated`, `physical_observation_acquired`, `performance_qualified` et `claude_style_visa` restent false, y compris lors d'un contrôle de matériel complet.

Relire dans les désassemblages les quatre méthodes exactes : public instance `()V`, annotations Test, garde D20 et contrats d'opt-in/run, champs reçus ; C18/CW076 portent la garde dans leur vraie méthode Before, C14 dans la méthode Test ; contrôler les détails KeyInfo v2. `dexdump` ne produit **pas** le format smali attendu par le supplément APK. L'outil ne transforme pas son texte pour prétendre satisfaire ce parseur. Les textes complets des DEX propriétaires peuvent être volumineux ; prévoir l'espace de sortie avant exécution.

La vraie paire signée sera ensuite vérifiée normalement par admission complète **et** supplément APK existant. Un résultat DEX ne remplace aucune identité de paire, certificat, UID ou preuve physique.

Seule vérification exécutée ici : invocation négative sur un chemin `.dex` inexistant, sortie 2, `material_complete=false`, tous les statuts d'admission/visa false. Aucun DEX synthétique ou réel n'a été désassemblé dans cette préparation.
