#!/bin/sh
# Témoin reproductible GK-107-01 : empreinte du pack de contenu périmée.
# À lancer à la racine d'un clone propre au SHA 47dc6e61b84fea1c664e7dedb6b745a5e2707a41.
R=content/src/main/resources
echo "attendu (base-fr.sha256) : $(cat $R/base-fr.sha256)"
echo "réel    (base-fr.json)   : $(sha256sum $R/base-fr.json | cut -d' ' -f1)"
git log --oneline -1 -- $R/base-fr.json
git log --oneline -1 -- $R/base-fr.sha256
