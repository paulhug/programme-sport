# Guidage — fin d'une sortie récupérée

Lot `4491d338cc100607d16889c644ba471b164714b7`. Terminer une sortie récupérée après arrêt du processus purge son instantané de guidage même si la page de guidage n'a pas été rouverte. Le STOP du journal précède ce nettoyage ; si le STOP est refusé, les octets de reprise restent identiques et la reprise/relecture reste possible.

Contre-épreuve fonctionnelle :2cas dont1échec avant correction, puis **2/2PASS**. Vrais runtimes d'enregistrement/guidage et vrais fichiers ResumeSnapshotStore ; adaptateur de journal synthétique privé. La tentative initiale avec persistance chiffrée s'arrête sur le fsync de répertoire non disponible sous Windows, avant le comportement testé ; elle est conservée séparément. Aucune garantie de production n'a été affaiblie et ces essais ne qualifient ni chiffrement, ni fsync natif, ni mort réelle sur téléphone.

L'échec éventuel du nettoyage lui-même fait l'objet d'un lot distinct ; cette réception ne le déclare pas corrigé.
