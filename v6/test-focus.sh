#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
source ./env.sh
python3 tests/mock.py
t=$(mktemp -d "$PWD/build/run.XXXXXXXX")
javac -proc:none --release 17 -cp "$1:build/candidate/${A##*/}:$CP" -d "$t" $(find build/stubs -name '*.java') tests/FocusTest.java tests/Extra.java
for vm in java "${JAVA17:-/usr/lib/jvm/java-17-openjdk/bin/java}"; do "$vm" -Xverify:all -cp "$t:$1:build/candidate/${A##*/}:$CP" FocusTest "$2"; done
for vm in java "${JAVA17:-/usr/lib/jvm/java-17-openjdk/bin/java}"; do "$vm" -Xverify:all -cp "$t:$1:build/candidate/${A##*/}:$CP" Extra; done
