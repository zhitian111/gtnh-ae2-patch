#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
source ./env.sh
mkdir -p build/{fixture,stock,patched}
javac -cp "$ASM" -d build/tools tests/gt/Slice.java
python3 tests/gt/fixture.py build/fixture
javac --release 17 -d build/stock $(find build/fixture -name '*.java')
out="build/candidate/${G##*/}"
java -cp "build/tools:$ASM" Slice "$G" build/stock
java -cp "build/tools:$ASM" Slice "$out" build/patched
javac -proc:none -cp "build/stock:$A:$CP" -d build/stock tests/gt/{Check,Rules,Batch,Network,Auto}.java
for c in Check Rules;do
 java -Xverify:all -cp build/stock "$c" stock
 java -Xverify:all -Dgtnh.meinput.defer=false -cp build/patched:build/stock "$c" stock
done
java -Xverify:all -cp build/stock Auto original
java -Xverify:all -Dgtnh.meinput.auto=false -cp build/patched:build/stock Auto original
java -Xverify:all -Dgtnh.meinput.auto=false -cp build/patched:build/stock Check one
java -Xverify:all -Dgtnh.meinput.auto=false -cp build/patched:build/stock Rules optimized
for c in Rules Auto;do java -Xverify:all -cp build/patched:build/stock "$c" optimized;done
for jar in "$A" "build/candidate/${A##*/}";do
 java -Xverify:all -cp "build/stock:$jar:$CP" Network stock
 java -Xverify:all -cp "build/patched:build/stock:$jar:$CP" Network optimized
done
java -Xverify:all -cp build/stock Batch
java -Xverify:all -cp build/patched:build/stock Batch optimized
javac -proc:none -cp "$ASM:$CP" -d build/tools tests/gt/Parity.java
java -Xverify:all -cp "build/tools:$ASM:$CP" Parity "$G" "$out"
