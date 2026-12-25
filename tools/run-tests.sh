#!/bin/sh
# Plain-Java checks that need no Android SDK. Run from the project root: sh tools/run-tests.sh
set -e
OUT="${TMPDIR:-/tmp}/callertune-tests"
rm -rf "$OUT"; mkdir -p "$OUT/src/com/callertune/app"
cp app/src/main/java/com/callertune/app/Numbers.java "$OUT/src/com/callertune/app/"
# Copy compareNames out of UpdateInfo so the real code is tested, not a rewrite.
{
  echo "package com.callertune.app;"
  echo "public class NameCompare {"
  sed -n '/public static int compareNames/,/^    }/p' app/src/main/java/com/callertune/app/UpdateInfo.java
  echo "}"
} > "$OUT/src/com/callertune/app/NameCompare.java"
cp tools/PureJavaTests.java "$OUT/src/"
javac -d "$OUT/classes" "$OUT"/src/com/callertune/app/*.java "$OUT/src/PureJavaTests.java"
java -cp "$OUT/classes" PureJavaTests