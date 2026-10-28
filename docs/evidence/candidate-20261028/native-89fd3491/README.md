# Diagnostic reçu — campagne non qualifiée

Source `89fd3491ade3a2c3ab40baac3b4e9e5b0c5e5c4b`, run `40642989313`, job `122665212909`. Preuves : artefact `12797761464`. Aucun des trois cas n'est reçu.

Le scénario de capture s'arrête avec un crash Java `IllegalStateException` pendant la création/prélecture des nœuds Android d'accessibilité. Il conserve 24 PNG, sans reçu terminal. Le test ciblé suivant reproduit un dépassement réel : le guide lat_pulldown expose 45 actions personnalisées sur un nœud, contre 32 identifiants acceptés par le délégué Android Compose 1.12.1. Les messages de crash ne sont pas exportés.

Carte et notification : aucune exception Java collectée ; test runner dans Instrumentation.startActivitySync, thread principal dans HardwareRenderer.nSyncAndDrawFrame aux échantillons de 30/90 s (et 180 s pour la carte). Ces piles ne prouvent pas un défaut métier ni une panne GPU physique. Les fixtures suivantes utilisent l'horloge Compose existante pour ces deux lancements, sans changer le runtime ou le moteur cartographique.

Les 24 captures originales sont dans l'artefact ; aucun PNG de ce passage n'est copié ici, car ce scénario n'est pas terminé. JSON techniques seulement, fixtures SYNTHETIC. Toute réussite après correction reste à mesurer.
