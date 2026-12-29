#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
orig=$(realpath "$1")
out="$2"
java TerminalPatch.java "$orig" "$out"
new="$out/ae2fc-1.4.120-gtnh.jar"
python3 verify.py "$orig" "$new"
bash test.sh "$orig" 1
bash test.sh "$new" 8
if java TerminalPatch.java "$new" "$out/repatch" 2>/dev/null; then exit 1; fi
if java TerminalPatch.java "$orig" "$out" 2>/dev/null; then exit 1; fi
echo "PASS wrong input and overwrite refused"
