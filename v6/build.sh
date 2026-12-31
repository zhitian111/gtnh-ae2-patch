#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
source ./env.sh
kind=$1
case "$kind" in
 ae) src=$A ;;
 gt) src=$G ;;
 fc) src=$F ;;
 *) exit 2 ;;
esac
work=$(mktemp -d "$PWD/build/$kind.XXXXXXXX")
javac -proc:none -cp "$ASM" -d build/tools Patch.java Deferred.java
if [[ $kind == ae ]];then
 javac --release 8 -proc:none -cp "$A:$CP" -d "$work" Focus.java
fi
java -cp "build/tools:$ASM" Patch "$kind" "$src" "$work"
python3 pack.py "$kind" "$src" "$work" "$2"
