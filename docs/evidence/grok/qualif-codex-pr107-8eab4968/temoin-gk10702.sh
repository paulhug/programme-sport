#!/bin/sh
# Témoin GK-107-02 : à lancer à la racine d'un clone au SHA 8eab4968ee14b1dfc4b4ce64618a8166c06fe003.
echo "Assertion du test (FirstTrainingTest.kt:160) :"
sed -n 160p engine-core/src/test/kotlin/com/programmesport/FirstTrainingTest.kt
echo "Texte produit (FirstAssessment.kt) :"
grep -n "test maximal" engine-core/src/main/kotlin/com/programmesport/FirstAssessment.kt
git log --oneline -1 -- engine-core/src/main/kotlin/com/programmesport/FirstAssessment.kt
git log --oneline -1 -- engine-core/src/test/kotlin/com/programmesport/FirstTrainingTest.kt
