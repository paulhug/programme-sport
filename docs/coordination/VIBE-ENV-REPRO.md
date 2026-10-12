# Vibe — Reproduire l'environnement de build/test Android sans root

Procédure exacte utilisée le 11/10/2026 dans un sandbox Debian 13 sans root, sans Java préinstallé, réseau Debian/Google autorisé.

## JDK portables (user-land)
```bash
mkdir -p /tmp/aptroot/lists/partial /tmp/aptroot/cache/archives/partial
echo "deb [trusted=yes] http://deb.debian.org/debian trixie main
deb [trusted=yes] http://deb.debian.org/debian bookworm main" > /tmp/aptroot/sources.list
apt-get -o Dir::State=/tmp/aptroot -o Dir::Cache=/tmp/aptroot/cache \
  -o Dir::Etc::sourcelist=/tmp/aptroot/sources.list -o Dir::Etc::sourceparts=- update
cd /tmp
apt-get -o Dir::State=/tmp/aptroot -o Dir::Cache=/tmp/aptroot/cache \
  -o Dir::Etc::sourcelist=/tmp/aptroot/sources.list -o Dir::Etc::sourceparts=- \
  download openjdk-17-jdk-headless openjdk-17-jre-headless openjdk-21-jdk-headless openjdk-21-jre-headless
mkdir -p jdk17 jdk21
for d in openjdk-17-*.deb; do dpkg-deb -x $d jdk17; done
for d in openjdk-21-*.deb; do dpkg-deb -x $d jdk21; done
```
Les paquets Debian pointent `conf/*` vers `/etc/java-*-openjdk` (inaccessible sans root) : recopier chaque cible de lien rompu sous `/tmp/jdkN/etc/java-*-openjdk/...` et re-liér. Générer `cacerts` depuis les CA système (JKS, pas PKCS12 — le TrustStore JSSE ne recharge pas le PKCS12 vide) :
```java
// GenCacerts.java : KeyStore.getInstance("JKS") + cf.generateCertificates(/tmp/allcerts.pem)
```
Contrôle : `java TlsTest.java` doit lire https://services.gradle.org (TLS OK).

## SDK Android (user-land)
```bash
python3 -c "import urllib.request; urllib.request.urlretrieve('https://dl.google.com/android/repository/commandlinetools-linux-16111833_latest.zip','/tmp/clt.zip')"
mkdir -p /tmp/android-sdk/cmdline-tools && cd /tmp/android-sdk/cmdline-tools
python3 -c "import zipfile; zipfile.ZipFile('/tmp/clt.zip').extractall('.')"
chmod +x cmdline-tools/bin/*
JAVA_HOME=/tmp/jdk17/... PATH=$JAVA_HOME/bin:$PATH cmdline-tools/bin/sdkmanager \
  "platform-tools" "platforms;android-37" "build-tools;37.0.0"
```

## Exécution des bancs (variables essentielles)
```bash
export JAVA_HOME=/tmp/jdk17/usr/lib/jvm/java-17-openjdk-amd64      # toolchain Gradle 17 du projet
export ANDROID_HOME=/tmp/android-sdk                                # connectors/app-ui
export SPORT_TEST_JAVA_HOME=/tmp/jdk21/usr/lib/jvm/java-21-openjdk-amd64  # Robolectric SDK 36 exige Java 21
./gradlew :engine-core:test :connectors:testDebugUnitTest :app-ui:testDebugUnitTest :app-ui:assembleDebug
```

## Limites vérifiées
- **Pas de KVM** (`/dev/kvm` absent, CPU sans vmx/svm) : aucun émulateur, tests instrumentés compilés mais non exécutés. Chemin d'instrumentation disponible : workflows GitHub Actions de Grok Bot 3 (`grokbot/android-integration-pilot-2027`, ex. run 38180819030).
- **Pas de secrets de signature** : assemblage Debug seulement ; la signature Preview reste exclusivement côté Work.
- Flaky connu : `RunningProgramsJourneyTest.AdaptiveProgram...` (timeout Compose 10 s) échoue parfois sous charge de suite complète sur CPU partagé ; vert isolé (5 exécutions) — à traiter par augmentation du timeout, décision Work.
