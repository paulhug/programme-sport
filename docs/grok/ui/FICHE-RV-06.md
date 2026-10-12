# Fiche RV-06 — diagnostic de position visible

Corrigé sur `grok/ui-2027-outdoor-cursor`.

`NativeRouteMap` prend `diagnosticsEnabled: Boolean = false`. Le bouton et le panneau n'apparaissent que si la position est active et que ce drapeau est vrai. `RoutePlanner` passe `snapshot.settings.developerDiagnosticsEnabled`. Recentrer et le suivi restent visibles. Les anciens appels compilent encore, sans afficher le diagnostic.
