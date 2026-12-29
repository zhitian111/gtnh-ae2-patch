from pathlib import Path
import sys
d=Path(sys.argv[1])
pkg='com.glodblock.github.client.gui.container'
def stub(name,code):
    p=d/(name.split('.')[-1]+'.java')
    p.write_text('package '+name.rsplit('.',1)[0]+''';
import appeng.api.storage.data.*;
import com.glodblock.github.client.gui.container.*;
import java.util.*;
public '''+code+'\n')
stub('net.minecraft.server.MinecraftServer','''class MinecraftServer {
    public static int tick;
    public static final MinecraftServer server=new MinecraftServer();
    public static MinecraftServer func_71276_C(){return server;}
    public int func_71259_af(){return tick;}
}''')
stub('net.minecraft.inventory.ICrafting','interface ICrafting {}')
stub('net.minecraft.entity.player.EntityPlayer','class EntityPlayer implements net.minecraft.inventory.ICrafting { public net.minecraft.inventory.Container field_71070_bA;}')
stub('net.minecraft.entity.player.EntityPlayerMP','class EntityPlayerMP extends EntityPlayer {public Map<String,Long> sent=new HashMap<>();}')
stub('appeng.api.storage.data.IAEStack','interface IAEStack {IAEStack setStackSize(long n);}')
stub('appeng.api.storage.data.IAEItemStack','interface IAEItemStack extends IAEStack {IAEItemStack copy();String key(); long count();}')
stub('appeng.api.storage.data.IItemList','''interface IItemList extends Iterable<IAEItemStack> {
 boolean isEmpty(); void resetStatus(); void add(IAEStack item); IAEStack findPrecise(IAEStack item);
}''')
stub('appeng.api.storage.IMEMonitor','interface IMEMonitor {IItemList getStorageList();}')
stub('appeng.api.networking.storage.IBaseMonitor','interface IBaseMonitor {}')
stub('appeng.api.networking.security.BaseActionSource','class BaseActionSource {}')
stub('appeng.util.Platform','class Platform { public static boolean isServer(){return true;} }')
stub('com.glodblock.github.network.SPacketMEUpdateBuffer','''class SPacketMEUpdateBuffer {
 public static final Map<net.minecraft.entity.player.EntityPlayerMP,LinkedHashSet<IAEItemStack>> itemBuffer=new HashMap<>();
 public static void scheduleItemUpdate(net.minecraft.entity.player.EntityPlayerMP p,List<IAEItemStack> items){throw new AssertionError();}
 public static void flush(){
   itemBuffer.forEach((player,items)->{for(var i:items)player.sent.put(i.key(),i.count());});
   itemBuffer.clear();
 }
}''')
stub(pkg+'.base.FCContainerMonitor','''abstract class FCContainerMonitor extends net.minecraft.inventory.Container {
 public List<Object> field_75149_d=new ArrayList<>();
 public appeng.api.storage.IMEMonitor monitor;
 protected abstract void processItemList();
 public void update(){processItemList();}
}''')
stub(pkg+'.ContainerItemMonitor','''class ContainerItemMonitor extends com.glodblock.github.client.gui.container.base.FCContainerMonitor {
 public IItemList items;
 protected void processItemList(){throw new AssertionError();}
 public void postChange(appeng.api.networking.storage.IBaseMonitor m,Iterable<?> it,appeng.api.networking.security.BaseActionSource s){}
 protected void queueInventory(net.minecraft.inventory.ICrafting player){}
}''')
stub(pkg+'.base.FCContainerEncodeTerminal','class FCContainerEncodeTerminal extends ContainerItemMonitor {}')
for ext in ('','Ex'):
    stub(pkg+'.ContainerFluidPatternTerminal'+ext,'class ContainerFluidPatternTerminal'+ext+' extends '+pkg+'.base.FCContainerEncodeTerminal {}')
stub('appeng.api.networking.security.PlayerSource','''class PlayerSource extends BaseActionSource {
 public final net.minecraft.entity.player.EntityPlayer player;
 public PlayerSource(net.minecraft.entity.player.EntityPlayer p){player=p;}
}''')
stub('net.minecraft.inventory.Container','class Container {}')
