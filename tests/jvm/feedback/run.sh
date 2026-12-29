#!/usr/bin/env bash
# Run from the repository root with bash tests/jvm/feedback/run.sh
set -eu
classes=build/tests/feedback
source_dir=extensions/syncforreddit/src/main/java/app/morphe/extension/syncforreddit/ui/feedback/record
javac -d "$classes" "$source_dir/Scrub.java" tests/jvm/feedback/ScrubTest.java
java -cp "$classes" app.morphe.extension.syncforreddit.ui.feedback.record.ScrubTest
