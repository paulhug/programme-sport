# Transmission des reçus natifs

Le [run41944911632](https://github.com/paulhug/programme-sport/actions/runs/41944911632), source21ea99cf, est clos **INFRA**. Le préflight KVM ouvre et referme réellement le device, le disque, le boot et les installations réussissent. L’instrumentation02a termine avec `OK (1 test)` et sortie0, mais aucun JSON de mesure ne figure dans son flux ou le logcat conservé. Aucun temps callback ne peut être attribué ; f220, Compose et reader ne sont pas exécutés. La disparition du println reste inexpliquée.

Original GitHub13378943290, SHA256 `30fe46cb586e9c8b298ef280dd819e21ed5542b49060445208f0e92f20a8b4ac`, conservé hors Git. L’archive jointe normalise seulement le préfixe des chemins ; chaque contenu reste identique, avec correspondance et empreintes. Les trois runs antérieurs et leurs verdicts restent conservés.

La correction sérialise le JSON gelé une seule fois puis transmet exactement cette chaîne par println et par statut Instrumentation, avec une clé différente SDK/Compose. Cela intervient après les fenêtres existantes : seuil exclusif5s, gardes, assertions et chronologie produit inchangés. Les nouveaux overlays complets versionnés sont nécessaires aux sources anciennes qui n’ont pas ces fichiers ; les anciens overlays restent intacts.

Le parseur exige une clé exacte unique, les types requis, le même PID et un verdict JUnit cohérent. Les miroirs strictement identiques comptent pour une seule mesure ; ambiguïté ou preuve absente reste INFRA. Un vrai timeout typé reste RED. Root a exécuté9 nouveaux cas du parseur,5 cas historiques SDK et7 cas Compose : tous PASS. Ce sont des tests Python synthétiques, aucune mesure native nouvelle. L’émission a seulement reçu un contrôle de types API Android officiel ; la compilation des fixtures complètes sera effectuée par la CI.

Le préalable Compose reste fermé : source21ea/run419449 ne fournit pas quatre PASS. Aucun résultat SDK futur, correctif S21, cache hors ligne, rendu géographique, signature ou visa final n’est revendiqué.
