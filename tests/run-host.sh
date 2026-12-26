#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p outtests/host
j="${JSON_JAR:-$PWD/../glyph-studio/toolchain/json-20250107.jar}"
if [ ! -f "$j" ]; then
 j="$PWD/outtests/json-20250107.jar"
 curl -fLsS https://repo.maven.apache.org/maven2/org/json/json/20250107/json-20250107.jar -o "$j"
fi
classes=(src/io/bonnielyser/PetSummary.java tests/PetSummaryTest.java src/io/bonnielyser/Learner.java src/io/bonnielyser/Dataset.java tests/LearnerTest.java tests/host/DatasetTest.java tests/host/android/util/AtomicFile.java)
if command -v javac >/dev/null; then
 javac --release 17 -cp "$j" -d outtests/host "${classes[@]}"
else
 java -jar "${ECJ_JAR:-$PWD/../glyph-studio/toolchain/ecj-3.42.0.jar}" -17 -proc:none -cp "$j" -d outtests/host "${classes[@]}"
fi
for test in LearnerTest DatasetTest PetSummaryTest; do java -cp "$j:outtests/host" "io.bonnielyser.$test"; done
