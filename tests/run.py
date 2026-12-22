"""Test real 695 MECraftingInventory, ItemList, MachineSource and PlayerSource in isolation.
Usage: python3 tests/run.py <jdk25-bin> <generator.jar> <original.jar> <fastutil-8.5.12.jar> <guava17.jar> <forge-universal.jar> [java17]
Never add test stubs to mods. Does not load the game, the world or Forge.
"""
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile
import subprocess, sys, os

root = Path(__file__).resolve().parents[1]
jdk, generator, original, fastutil, guava, forge = (Path(f).resolve() for f in sys.argv[1:7])
java_bin = jdk / ('java.exe' if os.name == 'nt' else 'java')
javac_bin = jdk / ('javac.exe' if os.name == 'nt' else 'javac')
jvms = [java_bin] + sys.argv[7:]
types = {
'appeng.api.AEApi': 'class AEApi { public static IAppEngApi instance(){ return () -> appeng.util.item.ItemList::new; }}',
'appeng.api.IAppEngApi': 'interface IAppEngApi { appeng.api.storage.IStorageHelper storage(); }',
'appeng.api.storage.IStorageHelper': 'interface IStorageHelper { IItemList<IAEItemStack> createItemList(); }',
'appeng.api.storage.IMEMonitor': '''interface IMEMonitor<T extends IAEStack> extends IMEInventory<T> {
    IItemList<T> getStorageList();
}''',
'appeng.api.storage.data.IAEStack': '''interface IAEStack<T extends IAEStack> {
    long getStackSize(); void decStackSize(long by); boolean isMeaningful(); T copy();
}''',
'appeng.api.storage.data.IAEItemStack': '''interface IAEItemStack extends IAEStack<IAEItemStack> {
    IAEItemStack copy();
}''',
'appeng.api.networking.IGrid': 'interface IGrid {}',
'appeng.api.networking.IGridNode': 'interface IGridNode { IGrid getGrid(); }',
'appeng.api.networking.security.IActionHost': 'interface IActionHost { IGridNode getActionableNode(); }',
'appeng.me.cache.NetworkMonitor': '''class NetworkMonitor implements appeng.api.storage.IMEMonitor<IAEItemStack> {
    public int calls;
    public boolean restrict;
    public IGrid grid;
    public IItemList<IAEItemStack> data;
    public IGrid getGrid(){return grid;}
    public IItemList<IAEItemStack> getStorageList(){return data;}
    public IAEItemStack extractItems(IAEItemStack item, appeng.api.config.Actionable mode, BaseActionSource src) {
        if(mode != appeng.api.config.Actionable.SIMULATE) throw new AssertionError("Real extraction!");
        ++calls;
        if(item.getStackSize() <= 0 || (restrict && item.hashCode() == 1)) return null;
        IAEItemStack r = item.copy();
        if(restrict && item.hashCode() == 2) r.decStackSize(r.getStackSize()-12);
        return r;
    }
    public IAEItemStack injectItems(IAEItemStack i,appeng.api.config.Actionable a,BaseActionSource s){throw new AssertionError();}
    public appeng.api.storage.StorageChannel getChannel(){ throw new AssertionError(); }
}''',
'net.minecraft.entity.player.EntityPlayer':'class EntityPlayer {}',
'net.minecraft.util.IChatComponent':'interface IChatComponent {}',
'net.minecraft.util.ChatComponentTranslation':'class ChatComponentTranslation implements IChatComponent {}',
}
for path in ('com.glodblock.github.common.tile.TileLevelMaintainer','appeng.parts.automation.PartExportBus'):
    name = path.split('.')[-1]
    types[path] = f'''record {name}(IGridNode node) implements IActionHost {{
        public IGridNode getActionableNode() {{ return node; }}
    }}'''

from add_stubs import extend
extend(types)
types['com.glodblock.github.common.parts.PartFluidExportBus']=types['appeng.parts.misc.PartInterface'].replace('PartInterface','PartFluidExportBus')
key="appeng.api.storage.data.IAEStack"
types[key]=types[key].replace("boolean isMeaningful();","""boolean isMeaningful();
    default long getCountRequestable(){return 0;}
    default T setCountRequestable(long n){throw new AssertionError();}
    default T setCraftable(boolean b){throw new AssertionError();}
    default T reset(){throw new AssertionError();}
""")
key="appeng.api.storage.data.IAEItemStack"
types[key]=types[key].replace("IAEItemStack copy();","IAEItemStack copy(); default void add(IAEItemStack x){throw new AssertionError();} default void incStackSize(long by){throw new AssertionError();}")

def check(cmd, wd, failure=False):
    p = subprocess.run(list(map(str,cmd)),cwd=wd, capture_output=True,text=True)
    if bool(p.returncode) != failure:
        print(p.stdout,p.stderr)
        raise RuntimeError(cmd[0])
    return p.stdout + p.stderr

with TemporaryDirectory() as folder:
    wd = Path(folder)
    generate = [java_bin,'-jar',generator]
    assert 'SHA-256 mismatch' in check(generate+[generator],wd,True)
    assert not (wd/'candidate-695').exists()
    print(check(generate+[original],wd).strip())
    candidate, = (wd/'candidate-695').glob('*.jar')
    assert 'FileAlreadyExists' in check(generate+[original],wd,True)
    with ZipFile(original) as a, ZipFile(candidate) as b:
        assert not b.testzip()
        assert set(b.namelist())-set(a.namelist()) == {'appeng/crafting/GTNH284AutoSnapshot.class','appeng/crafting/GTNH284Interface.class'}
        assert {i for i in a.namelist() if a.read(i)!=b.read(i)} == {'appeng/util/item/HashBasedItemList.class','appeng/crafting/MECraftingInventory.class','appeng/helpers/MultiCraftingTracker.class','appeng/crafting/v2/CraftingContext.class','appeng/tile/networking/TileController.class'}
        print('PASS digest, overwrite refusal, CRC and per-entry diff',len(a.namelist()),'->',len(b.namelist()))
    power = wd / "power"
    power.mkdir()

    def make(name, body):
        f = power / (name.split('.')[-1] + '.java')
        f.write_text('package ' + name.rsplit('.', 1)[0] + '; public ' + body + chr(10))

    make('appeng.api.networking.energy.IEnergyGrid','interface IEnergyGrid { double getEnergyDemand(double limit); boolean getHasInfiniteStore(); }')
    make('appeng.me.GridAccessException','class GridAccessException extends Exception {}')
    make('appeng.me.helpers.AENetworkProxy','''class AENetworkProxy {
 public appeng.api.networking.energy.IEnergyGrid grid;
 public boolean offline;
 public appeng.api.networking.energy.IEnergyGrid getEnergy() throws appeng.me.GridAccessException {
   if(offline)throw new appeng.me.GridAccessException();return grid;
 }
}''')
    make('appeng.tile.grid.AENetworkPowerTile','''class AENetworkPowerTile {
 public final appeng.me.helpers.AENetworkProxy proxy=new appeng.me.helpers.AENetworkProxy();
 public appeng.me.helpers.AENetworkProxy getProxy(){return proxy;}
 protected double getFunnelPowerDemand(double limit){return limit+0.375;}
}''')

    check([javac_bin, '--release', '8', '-d', power, *power.glob('*.java')], wd)
    check([java_bin, root/'tests/PowerFixture.java', candidate, power], wd)
    check([javac_bin, '--release', '17', '-cp', power, '-d', power, root/'tests/PowerBehavior.java'], wd)
    for vm in jvms:
        print(check([vm, '-Xverify:all', '-cp', power, 'PowerBehavior'], wd).strip())

    files = [root/'tests'/'Fluid.java',root/'tests'/'Cells.java',root/'tests'/'Smoke.java',root/'tests'/'Tracker.java',root/'tests'/'Interfaces.java']
    for name, body in types.items():
        pkg, simple = name.rsplit('.',1)
        f = wd/(simple+'.java')
        f.write_text('package '+pkg+''';
import appeng.api.storage.data.*;
import appeng.api.networking.crafting.*;
import com.google.common.collect.*;
import java.util.concurrent.*;
import net.minecraft.world.World;
import appeng.api.networking.*;
import appeng.api.networking.security.*;
public '''+body+'\n')
        files.append(f)
    check([javac_bin,'--release','17','-proc:none','-cp',os.pathsep.join(map(str,[original,guava,forge,fastutil])),'-d',wd,*files],wd)
    for java in jvms:
        cp=os.pathsep.join(map(str,[wd,candidate,fastutil,guava,forge]))
        for m in ('pair','off','unknown','global-off'):
            args=['-Dgtnh284.ae2='+('off' if m=='global-off' else 'fast'),'-Dgtnh284.ae2.fluidBus='+('pair' if m=='global-off' else m),'-Dgtnh284.ae2.iface=guard','-Dgtnh284.ae2.iface.at=0,100,64,200','-Dgtnh284.ae2.cells=filter']
            print(check([java,'-Xverify:all',*args,'-cp',cp,'Fluid',m],wd).strip())
        for m in ('off','filter','bad','global-off'):
            cmd=[java,'-Xverify:all','-Dgtnh284.ae2='+('off' if m=='global-off' else 'fast'),'-Dgtnh284.ae2.cells='+('filter' if m=='global-off' else m),'-cp',cp,'Cells']
            print(check(cmd+['test'],wd).strip())
            if m in ('off','filter'):print(m,check(cmd+['bench'],wd).strip())
        selectors=["0,100,64,200,"+tail for tail in ('part,NORTH','dual','dual-part,SOUTH','dual-p2p,UP,in,9000000001','dual-p2p,DOWN,out,9000000001')]
        for mode in ('guard','pair','check','off','unlisted'):
            cp=os.pathsep.join(map(str,[wd,candidate,fastutil,guava,forge]))
            props=['-Dgtnh284.ae2=fast','-Dgtnh284.ae2.iface='+('pair' if mode=='unlisted' else mode)]
            if mode!='unlisted':props.append('-Dgtnh284.ae2.iface.at='+'+'.join(selectors))
            log=check([java,'-Xverify:all',*props,'-cp',cp,'Interfaces',mode],wd)
            assert 'PASS interfaces' in log
            for key in selectors:
                if mode in ('guard','pair'):
                    assert log.count('action=skip at='+key+' ')==1
                    assert log.splitlines().count('[AE2-284-IF] action=pair at='+key)==int(mode=='pair')
                elif mode!='off':
                    assert 'action=check at='+key+' ' in log and 'action=verify at='+key+' ' in log
            if mode in ('check','off','unlisted'):
                assert 'action=skip' not in log and 'action=pair' not in log
            if mode=='off':assert '[AE2-284-IF]' not in log
            if mode=='check':
                capture=wd/'host.log'
                capture.write_text(log)
                report=check([sys.executable,root/'summarize.py',capture],wd)
                for key in selectors: assert 'at='+key+' models=' in report
            print(java,log.splitlines()[-1])
        for mode in ['original','default','check','off','bad-value','fast']:
            jar = original if mode == 'original' else candidate
            prop = [] if mode in ('original','default') else ['-Dgtnh284.ae2='+mode]
            cp = os.pathsep.join(map(str,[wd,jar,fastutil,guava,forge]))
            log = check([java,'-Xverify:all',*prop,'-cp',cp,'Smoke',mode],wd)
            assert log.count("PASS ")==10
            if mode in ('check','default'):
                assert log.count("mismatch=0 ") == 4 and log.count("mismatch=2 ") == 2
                assert log.count('[AE2-284]') == 6
            elif mode=='fast':
                assert log.count('mode=fast')==2 and log.count('calls=0\n')==3
            else:
                assert '[AE2-284]' not in log
            print('PASS',java,mode,', '.join(s for s in log.splitlines() if s.startswith(('PASS level','PASS export'))))
        for mode in ['original','default','check','off','guard','pair','invalid','no-allow','global-off','global-check']:
            jar=original if mode=='original' else candidate
            cp=os.pathsep.join(map(str,[wd,jar,fastutil,guava,forge]))
            props=['-Dgtnh284.ae2='+('off' if mode=='global-off' else 'check' if mode=='global-check' else 'fast')]
            if mode!='no-allow':
                props+=['-Dgtnh284.ae2.iface.at=0,100,64,200']
            if mode!='default':
                props+=['-Dgtnh284.ae2.iface='+('pair' if mode in ('no-allow','global-off','global-check') else mode)]
            log=check([java,'-Xverify:all',*props,'-cp',cp,'Tracker',mode],wd)
            assert 'PASS preflight' in log
            assert 'PASS interface-snapshot' in log
            if mode in ('default','check','no-allow','global-check'):
                assert 'action=check at=0,100,64,200 slot=1 damage=2 tagged=true count=61 pattern=false emitter=false' in log
                assert 'action=verify' in log and 'mismatch=2 ' in log
                assert 'action=skip' not in log and 'action=pair' not in log
            elif mode in ('guard','pair'):
                assert 'action=skip at=0,100,64,200 slot=1' in log
                if mode=='pair':
                    assert 'action=pair' in log and 'PASS same-job calls=1024 ' in log
                else:
                    assert 'action=pair' not in log and 'action=verify' not in log
            else:
                assert '[AE2-284-IF]' not in log
            print('PASS Tracker',mode,', '.join(s for s in log.splitlines() if s.startswith(('PASS preflight','PASS same-job'))))
print("PASS all checks")
