"""Check the exact set of new and modified methods in the pinned AE2FC jar."""
from pathlib import Path
from zipfile import ZipFile
import re
import subprocess
import sys

stock, patched = map(Path, sys.argv[1:])
prefix = 'com/glodblock/github/client/gui/container/ContainerFluidPatternTerminal'
buffer = 'com/glodblock/github/network/SPacketMEUpdateBuffer.class'
targets = {prefix + suffix + '.class' for suffix in ('', 'Ex')} | {buffer}

def methods(jar, entry):
    out = subprocess.check_output(['javap', '-p', '-c', '-cp', jar, entry[:-6].replace('/', '.')], text=True)
    result = {}
    for method in re.split(r'(?=^  [^ \n])', out, flags=re.M):
        if '    Code:' not in method:
            continue
        key = method.splitlines()[0].strip()
        assert key not in result
        result[key] = re.sub(r'#\d+\s+', '# ', method.rstrip('}\n'))
    return result

if not __debug__:
    raise SystemExit('Assertions required')
with ZipFile(stock) as a, ZipFile(patched) as b:
    assert not b.testzip()
    assert a.namelist()==b.namelist() and len(set(b.namelist()))==len(b.namelist())
    assert {n for n in a.namelist() if a.read(n)!=b.read(n)} == targets
    for target in sorted(targets):
        old, new = methods(stock,target), methods(patched,target)
        assert old and old.keys() <= new.keys()
        changed = [k for k in old if old[k]!=new[k]]
        added = new.keys()-old.keys()
        if target == buffer:
            assert not added and len(changed)==1 and 'void scheduleItemUpdate(' in changed[0],changed
        else:
            assert not changed and len(added)==2 and {k.split('(')[0] for k in added} == {
                'protected void processItemList','public void postChange'}, (changed,added)
        print('PASS', target, 'unchanged',len(old)-len(changed),'changed',len(changed),'added',len(added))
