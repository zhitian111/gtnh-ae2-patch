import runpy
from pathlib import Path
import sys
env=runpy.run_path('../terminal/fixture.py')
d=Path(sys.argv[1])
stub,pkg=env['stub'],env['pkg']
stub(pkg+'.base.FCBaseContainer', 'class FCBaseContainer extends net.minecraft.inventory.Container {}')
path=d/'FCContainerMonitor.java'
path.write_text(path.read_text().replace('extends net.minecraft.inventory.Container','extends FCBaseContainer').replace(' public void update()', '''
 protected appeng.items.contents.PinsHandler pinsHandler = new appeng.items.contents.PinsHandler();
 protected abstract void queueInventory(net.minecraft.inventory.ICrafting player);
 public void onListUpdate(){throw new AssertionError();}
 public void update()'''))
stub('appeng.items.contents.PinsHandler','''class PinsHandler {
 public IAEItemStack[] pins = new IAEItemStack[0];
 public IAEItemStack[] getEnabledPins(){return pins;}
}''')
for parent,child in [('ContainerItemMonitor','ContainerCraftingWireless'),('ContainerFluidPatternTerminal','ContainerFluidPatternWireless'),('ContainerFluidPatternTerminalEx','ContainerFluidPatternExWireless')]:
    stub(pkg+'.'+child,'class '+child+' extends '+parent+' {}')
