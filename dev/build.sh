#!/bin/bash
# build.sh <伺服器資料夾>：對著真的 Spigot 編譯，做出 target/RandomScenery.jar
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; cd "$(dirname "$0")/.."; S=$(realpath "${1:?server folder}"); J=${JDK:-/usr/lib/jvm/java-25-openjdk-amd64/bin}
rm -rf target/classes; mkdir -p target/classes
$J/javac -nowarn -proc:none --release 21 -encoding UTF-8 -cp "$(ls $S/bundler/libraries/*.jar | tr '\n' ':')" -d target/classes $(find src/main/java -name '*.java') 2>&1 | grep -v '^Note'
cp -r src/main/resources/. target/classes/; printf 'paperweight-mappings-namespace: mojang\n' > target/m
$J/jar --create --file target/RandomScenery.jar --manifest target/m --date 2026-01-01T00:00:00Z -C target/classes . && ls -l target/RandomScenery.jar
