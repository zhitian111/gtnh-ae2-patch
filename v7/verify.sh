#!/bin/bash
set -euo pipefail
pkg=com.glodblock.github.client.gui.container
for variant in v6 v7; do
  jar=$1
  if [[ $variant == v7 ]]; then jar=$2; fi
  d=$(mktemp -d "$3/$variant.XXXXXXXX")
  python3 tests.py "$d"
  javac --release 17 -d "$d" "$d"/*.java ../terminal/Check.java CheckV7.java
  java Fixture.java "$jar" "$d"
  for vm in java "${JAVA17:-/usr/lib/jvm/java-17-openjdk/bin/java}"; do
    echo "Testing $variant on $vm"
    "$vm" -Xverify:all -cp "$d" "$pkg.CheckV7" "$variant"
    if [[ $variant == v7 ]]; then
      for flag in disableThrottle disablePinCoalescing;do
        "$vm" -Xverify:all "-Dgtnh284.ae2fc.$flag=true" -cp "$d" "$pkg.CheckV7" "$variant"
      done
    fi
  done
done
