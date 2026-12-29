#!/bin/bash
# Run from this directory with a JDK 25 on PATH.
set -euo pipefail
d=$(mktemp -d)
trap 'rm -rf -- "$d"' EXIT
python3 fixture.py "$d"
javac --release 17 -d "$d" "$d"/*.java Check.java
java Fixture.java "$1" "$d"
for vm in java ${JAVA17:+"$JAVA17"}; do
    echo "Testing $vm, background interval $2"
    "$vm" -Xverify:all -cp "$d" com.glodblock.github.client.gui.container.Check "$2"
    if [[ "$2" == 8 ]]; then
        echo "Testing original behavior with throttle disabled"
        "$vm" -Dgtnh284.ae2fc.disableThrottle=true -Xverify:all -cp "$d" com.glodblock.github.client.gui.container.Check 1
    fi
done
