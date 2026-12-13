#!/usr/bin/env bash
# Fork only: build the unsigned FOSS release APK on a machine without GitHub Actions, the same
# steps as .github/workflows/fork-release-apk.yml. Made for Annan's NixOS machines: time-machine,
# or a wsl-host builder from time-machine with
#   OFFLOAD_HOST=kingalif offload --pull androidApp/build/outputs/apk/release -- scripts/build-release-offload.sh
# Android Gradle Plugin downloads the SDK parts it needs into ~/android-sdk; writing the license
# file below accepts the Android SDK license there (Annan approved that, 2026-12-13). Sign the
# result afterwards, like CI's output.
#
# On NixOS, Gradle's own JDK downloads can't run (generic Linux binaries; Gradle then reports
# "Unpacked JDK archive does not contain a Java home"), so the build runs on Nix's JDK 21: the
# daemon criteria file (which asks for Microsoft's JDK) is set aside for the build and put back
# after, along with gradle.properties.
set -euo pipefail
export ANDROID_HOME=$HOME/android-sdk
mkdir -p "$ANDROID_HOME/licenses"
printf '\n24333f8a63b6825ea9c5514f83c2829b004d1fee\n8933bad161af4178b1185d1a37fbf41ea5269c55\nd56f5187479451eabf01fb78af6dfcb131a6481e\n' \
  > "$ANDROID_HOME/licenses/android-sdk-license"
[ -f local.properties ] || echo "sdk.dir=$ANDROID_HOME" > local.properties

libs=composeApp/src/commonMain/composeResources/files/aboutlibraries.json
cp gradle.properties gradle.properties.fork-build-bak
cp "$libs" "$libs.fork-build-bak"
mv gradle/gradle-daemon-jvm.properties gradle/gradle-daemon-jvm.properties.fork-build-bak
restore() {
  mv gradle.properties.fork-build-bak gradle.properties
  mv "$libs.fork-build-bak" "$libs" # exportLibraryDefinitions rewrites it for the APK
  mv gradle/gradle-daemon-jvm.properties.fork-build-bak gradle/gradle-daemon-jvm.properties
}
trap restore EXIT
printf '\nisFullBuild=false\norg.gradle.java.installations.auto-download=false\n' >> gradle.properties

workers=$(( $(nproc) > 6 ? 6 : $(nproc) ))
# Kotlin compiles inside Gradle's own JVM: one heap to size (a wsl-host VM has ~7 GB).
# Two runs, like CI's two steps: in one, Gradle 9 refuses the build (composeApp's resource copy
# reads exportLibraryDefinitions' output without declaring it).
gradle() {
  nix shell nixpkgs#jdk21_headless -c ./gradlew --no-daemon --max-workers="$workers" \
    -Dorg.gradle.jvmargs="-Xmx4608m -XX:+UseParallelGC" -Pkotlin.compiler.execution.strategy=in-process "$@"
}
gradle exportLibraryDefinitions
gradle androidApp:assembleRelease
