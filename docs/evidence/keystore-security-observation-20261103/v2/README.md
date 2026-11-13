# Reçu KeyInfo v2 : détail contrôlé et niveau agrégé

Base `fb2a687d7881370951cfe52a2a8375b9237f9e8e`. Le contrat v2 conserve
les huit niveaux agrégés et ajoute leur métadonnée contrôlée, sans alias ni texte
d'exception. `Detail.level` est l'unique mapping pour empêcher la divergence des
deux champs. TEE, StrongBox et UNKNOWN_SECURE restent distincts ; aucune valeur
moderne inconnue ne se rabat sur le booléen historique. L'ancien opt-in v1 est refusé.

- **5/5 tests hôte PASS**, 0 ignoré, durée totale 144 ms. XML et journal joints.
- **Compilation AndroidTest ciblée PASS**, code retour 0, journal sans diagnostic.
- Runtime et arbre16 figés identiques aux preuves v1 ; sources nouvelles et
  empreintes de provenance joints. Compilations en overlays séparés, gardes
  source/profil conservées, aucun nouveau build APK ou DEX.
- Relecture physical_intake favorable : mapping unique, legacy distinct,
  catégories d'absence/exception sans données sensibles, aucun accès/effet nouveau.

Les fichiers v1 du dossier parent conservent l'historique ; ils ne constituent
pas le résultat du delta v2. Aucun résultat KeyInfo physique n'est acquis ici.
