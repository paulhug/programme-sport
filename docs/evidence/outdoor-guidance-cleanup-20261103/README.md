# Outdoor — arrêt enregistré et nettoyage secondaire

Lot `cab93d503cbdb9eb9c80f9064ea9988be5f70b15`. Un STOP effectivement enregistré reste terminé si le nettoyage du guidage échoue. L'arrêt audio et le nettoyage sont tentés indépendamment ; un arrêt audio non confirmé ou un résidu sont signalés. Chaque nouveau START retire l'ancien snapshot avant création, sinon il est refusé. Le STOP canonique précédent est conservé, même après recréation.

Une création partielle reconstruite utilise sa propre identité et ses mesures, jamais celles de la sortie terminée précédente. Aucun nouveau journal, format, seuil temporel ou chiffrement.

Contre-épreuves :4échecs parmi7cas, puis1échec ciblé d'identité supplémentaire. Réception finale :**7/7PASS**, revue indépendante favorable. Les labels de fichiers contiennent18, mais le runtime de base est bien **source16**, avec overlays explicitement identifiés. Vrais runtimes et fichiers de reprise, journal synthétique pour ce raccord ; aucune qualification physique, de chiffrement ou de fsync déduite.
