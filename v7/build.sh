#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
P=${P:-"$HOME/.local/share/PrismLauncher"}
export PATH="$P/java/java-runtime-epsilon/bin:$PATH"
L="$P/libraries/org/ow2/asm"
asm="$L/asm/9.10.1/asm-9.10.1.jar:$L/asm-tree/9.10.1/asm-tree-9.10.1.jar:$L/asm-analysis/9.10.1/asm-analysis-9.10.1.jar"
jar=ae2fc-1.4.120-gtnh.jar
old=${1:-../v6/build/candidate/$jar}
mkdir -p build
t=$(mktemp -d build/run.XXXXXXXX)
echo "$t"
javac -cp "$asm" -d "$t" Upgrade.java
java -cp "$t:$asm" Upgrade "$old" "$t/overlay"
python3 pack.py "$old" "$t/overlay" "$t/$jar"
bash verify.sh "$old" "$t/$jar" "$t"
sha256sum "$t/$jar"
