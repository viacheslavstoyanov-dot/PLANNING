#!/usr/bin/env bash
# Standalone parser checks; JSON stub is used only for compiling Task without Android SDK.
set -euo pipefail
cd "$(dirname "$0")/.."
temp="$(mktemp -d)"
trap 'rm -rf "$temp"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$temp" \
  tools/parser-test/org/json/JSONObject.java \
  app/src/main/java/ua/planning/tasks/Task.java \
  app/src/main/java/ua/planning/tasks/VoiceParser.java \
  tools/parser-test/ua/planning/tasks/ParserTest.java
java -cp "$temp" ua.planning.tasks.ParserTest
