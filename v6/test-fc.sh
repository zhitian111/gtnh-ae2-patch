#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
source ./env.sh
for tag in original patched;do
 src=$F
 if [[ $tag == patched ]]; then src=build/candidate/${F##*/}; fi
 javap -cp "$src" -p -c com.glodblock.github.util.DualityFluidInterface | sed -E 's/^ +[0-9]+: +//;s/^(if[^ ]+|goto) +[0-9]+/\1 TARGET/;s/ +$//' >build/fc-$tag.txt
done
python3 - <<'PY'
from pathlib import Path
old=Path('build/fc-original.txt').read_text().splitlines()
new=Path('build/fc-patched.txt').read_text().splitlines()
idx=[i for i,x in enumerate(old) if i>old.index('  private boolean usePlan(int);') and 'Method getFluidGrid:' in x][:2]
i=idx[1]
assert old[i-1]=='aload_0' and 'requireNonNull' in old[i+1]
assert new==old[:i-1]+[old[idx[0]+2]]+old[i+1:]
print('PASS fluid monitor reuse only, including unchanged preflight and real transfer calls')
PY
