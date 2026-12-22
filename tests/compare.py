"""Compare method disassembly on the stock and generated AE2 jars, ignoring constant-pool renumbering."""
from pathlib import Path
import re, subprocess, sys
from zipfile import ZipFile
javap,stock,patch = [Path(p).resolve() for p in sys.argv[1:]]
def methods(jar,cls):
    result = subprocess.run([javap,'-p','-c','-s','-cp',jar,cls],text=True,capture_output=True,check=True).stdout
    out={}
    for part in re.split(r'(?=^  [^ \n])',result,flags=re.MULTILINE):
        if '    Code:' not in part:continue
        k=part.splitlines()[0].strip()
        if k in out: raise ValueError('Unexpected repeated method '+k)
        out[k]=re.sub(r'#\d+\s+', '# ',part.split('    Code:',1)[1]).rstrip('}\n')
    return out
with ZipFile(stock) as a,ZipFile(patch) as b:
    assert set(a.namelist()) <= set(b.namelist())
    assert len(set(b.namelist())) == len(b.namelist())
    assert not [n for n in b.namelist() if n.startswith('net/minecraft/')]
for cls,token in [('appeng.tile.networking.TileController','getFunnelPowerDemand(double)'),('appeng.crafting.MECraftingInventory','MECraftingInventory(appeng.api.storage.IMEMonitor'),('appeng.crafting.v2.CraftingContext','CraftingContext(net.minecraft.world.World'),('appeng.helpers.MultiCraftingTracker','handleCrafting(int, long')]:
    x,y=methods(stock,cls),methods(patch,cls)
    changed=[k for k in x if x[k]!=y[k]]
    added=set(y)-set(x)
    assert len(changed)==1 and token in changed[0],changed
    assert len(added)==int(cls.endswith('MECraftingInventory')),added
    print('PASS',cls,'existing methods',len(x),'changed',len(changed),'added',len(added))
    for k in changed+sorted(added):print(' ',k)
x,y=methods(stock,'appeng.util.item.HashBasedItemList'),methods(patch,'appeng.util.item.HashBasedItemList')
changed=[k for k in x if x[k]!=y[k]]
added=list(set(y)-set(x))
assert len(changed)==2 and any('findPrecise(appeng.api.storage.data.IAEItemStack)' in k for k in changed) and any('putItemRecord(' in k for k in changed),changed
assert len(added)==1 and 'gtnh284$mark(' in added[0],added
print('PASS HashBasedItemList',changed,added)
