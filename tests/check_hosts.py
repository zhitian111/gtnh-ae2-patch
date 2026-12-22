"""Verify the real AE2, AE2FC and Forge symbols used by the test doubles and the two new routes."""
from pathlib import Path
import os,sys,subprocess,hashlib
from functools import lru_cache
from zipfile import ZipFile

if len(sys.argv)!=6: raise SystemExit("check_hosts.py javap stock695.jar ae2fc.jar forge.jar candidate.jar")
javap,stock,fc,forge,candidate=map(lambda p:Path(p).resolve(),sys.argv[1:])
for jar,digest in [(stock,'1601d33565f40478a073327ab50f76a127063b8917e3a192e302d54e0ac70a44'),
                   (fc,'eb28d4cd24934a1d69d4fc34d1e8022d968184d57f27a6706e54c1ba53a53b9a'),
                   (forge,'00d1ca02192c7efb87da95552ebf247021f1e1d642f86d0a03076314def11529')]:
    if hashlib.sha256(jar.read_bytes()).hexdigest()!=digest:raise SystemExit(f'Unexpected build {jar.name}')
    print('PASS pinned',jar.name)
with ZipFile(candidate) as new, ZipFile(stock) as old:
    protected = ('appeng/parts/', 'appeng/tile/', 'appeng/api/', 'appeng/me/')
    changed = {n for n in old.namelist() if n.startswith(protected) and new.read(n) != old.read(n)}
    assert changed == {'appeng/tile/networking/TileController.class'}, changed
    assert not any(n.startswith(('com/glodblock/','net/minecraftforge/','net/minecraft/')) for n in new.namelist() if n not in old.namelist())
    assert b'com/glodblock/' not in new.read('appeng/crafting/GTNH284Interface.class')
    print('PASS controller-only change in endpoints, API and network. No bundled FC or platform classes')

cp=os.pathsep.join(map(str,[candidate,fc,forge]))
@lru_cache(None)
def dump(cls):
    return subprocess.run([javap,'-p','-c','-s','-cp',cp,cls],text=True,capture_output=True,check=True).stdout
def expect(cls,*items):
    data=dump(cls)
    for item in items:
        assert item in data, f'{cls} missing {item}'
    print('PASS',cls)
def inherits(cls,parent):
    expect(cls,'extends '+parent)

fcbase='com.glodblock.github.'
tile='appeng.tile.misc.TileInterface'
part='appeng.parts.misc.PartInterface'
p2p=fcbase+'common.parts.PartFluidP2PInterface'
tunnel='appeng.parts.p2p.PartP2PTunnel'
for cls in (tile,part):expect(cls,'appeng/helpers/DualityInterface."<init>"','appeng/helpers/DualityInterface.tickingRequest:')
for cls,base in ((fcbase+'common.tile.TileFluidInterface',tile),(fcbase+'common.parts.PartFluidInterface',part)):
    expect(cls,'extends '+base,base.replace('.','/')+'.tickingRequest:','util/DualityFluidInterface.tickingRequest:')
inherits(part,'appeng.parts.PartBasicState')
inherits('appeng.parts.PartBasicState','appeng.parts.AEBasePart')
expect('appeng.parts.AEBasePart','public net.minecraftforge.common.util.ForgeDirection getSide();','public appeng.api.networking.IGridNode getActionableNode();')
expect(p2p,'extends '+tunnel+'Static','appeng/helpers/DualityInterface.tickingRequest:','util/DualityFluidInterface.tickingRequest:', 'DualityInterface.sharedInventory')
expect(p2p+'$1','extends appeng.helpers.DualityInterface','appeng/helpers/DualityInterface."<init>"','appeng/helpers/DualityInterface.tickingRequest:')
inherits(tunnel+'Static',tunnel+'<')
expect(tunnel,'extends appeng.parts.PartBasicState','public boolean isOutput();','public long getFrequency();','public T getInput();','public appeng.me.cache.helpers.TunnelCollection<T> getOutputs()')
expect('appeng.helpers.DualityInterface','MachineSource."<init>":(Lappeng/api/networking/security/IActionHost;)V','MultiCraftingTracker.handleCrafting:', 'Upgrades.CRAFTING')
expect('appeng.helpers.MultiCraftingTracker','GTNH284Interface.skip:','ICraftingGrid.beginCraftingJob:')
expect('appeng.crafting.GTNH284Interface',tile,part,fcbase+'common.tile.TileFluidInterface',fcbase+'common.parts.PartFluidInterface',p2p)
fluid=fcbase+'util.DualityFluidInterface'
expect(fluid,'IMEMonitor.getStorageList:','IItemList.findPrecise:', 'IMEInventory.extractItems:', 'IMEInventory.injectItems:')
assert 'beginCraftingJob:' not in dump(fluid)
print('PASS static checks only. No game launch.')
bus=fcbase+'common.parts.PartFluidExportBus'
expect(bus,'appeng/api/networking/security/MachineSource."<init>":(Lappeng/api/networking/security/IActionHost;)V','MultiCraftingTracker.handleCrafting:')
assert dump(bus).count("MultiCraftingTracker.handleCrafting:")==2
expect('appeng.crafting.GTNH284Interface',bus,'isActive:', 'getGrid:')
expect('appeng.util.item.HashBasedItemList','gtnh284$mark','GTNH284AutoSnapshot.CELLS','ObjectOpenHashSet.get:')
print('PASS fluid source, both export paths, hash filter')

expect('appeng.api.networking.energy.IEnergyGrid', 'boolean getHasInfiniteStore();')
expect('appeng.tile.networking.TileController', 'IEnergyGrid.getHasInfiniteStore:()Z', 'IEnergyGrid.getEnergyDemand:(D)D')
