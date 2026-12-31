"""Provide external APIs only. Slice.java supplies the game logic from the installed GT jar."""
from pathlib import Path
import sys
dest=Path(sys.argv[1])
def api(package,name,body):
 p=dest/package.replace('.','/')/(name+'.java')
 p.parent.mkdir(parents=True,exist_ok=True)
 p.write_text(f'package {package};\npublic '+body+'\n')
api('net.minecraft.item','ItemStack','''class ItemStack {
 public int field_77994_a; public String key;
 public ItemStack(String k,int n) {key=k;field_77994_a=n;}
 public static boolean func_77989_b(ItemStack a,ItemStack b) { return a==b; }
}''')
api('appeng.api.config','Actionable','enum Actionable {MODULATE,SIMULATE}')
api('appeng.api.config','PowerMultiplier','enum PowerMultiplier {CONFIG}')
api('appeng.api.networking.security','BaseActionSource','class BaseActionSource{public boolean isPlayer(){return false;}public boolean isMachine(){return false;}}')
api('appeng.me','GridAccessException','class GridAccessException extends RuntimeException{}')
api('appeng.api.storage.data','IAEStack','interface IAEStack<T extends IAEStack<T>> {long getStackSize(); T setStackSize(long n); void add(T t); T copy();}')
api('appeng.api.storage.data','IAEItemStack','interface IAEItemStack extends IAEStack<IAEItemStack> {net.minecraft.item.ItemStack getItemStack();}')
api('appeng.util.item','AEItemStack','''class AEItemStack implements appeng.api.storage.data.IAEItemStack {
 public String key;long n;
 public static AEItemStack create(net.minecraft.item.ItemStack i) {
   AEItemStack a=new AEItemStack();a.key=i.key;a.n=i.field_77994_a;return a; }
 public void add(appeng.api.storage.data.IAEItemStack t){ if(t!=null)n+=t.getStackSize(); }
 public AEItemStack copy(){var a=new AEItemStack();a.key=key;a.n=n;return a;}
 public AEItemStack setStackSize(long n){this.n=n;return this;}
 public long getStackSize(){return n;}
 public net.minecraft.item.ItemStack getItemStack(){return new net.minecraft.item.ItemStack(key, Math.toIntExact(n));}
}''')
api('appeng.api.storage.data','IItemList','interface IItemList extends java.lang.Iterable<IAEItemStack>{}')
api('gregtech.api.util','GTUtility','class GTUtility{public static net.minecraft.item.ItemStack copyAmount(int n,net.minecraft.item.ItemStack s){return new net.minecraft.item.ItemStack(s.key,n);}}')
api('appeng.api.storage','IMEMonitor','''interface IMEMonitor {
 appeng.api.storage.data.IItemList getStorageList();
 appeng.api.storage.data.IAEStack extractItems(appeng.api.storage.data.IAEStack r,appeng.api.config.Actionable a,appeng.api.networking.security.BaseActionSource src);
}''')
api('appeng.api.networking.storage','IStorageGrid','interface IStorageGrid {appeng.api.storage.IMEMonitor getItemInventory();}')
api('appeng.api.networking.energy','IEnergyGrid','interface IEnergyGrid {double extractAEPower(double d,appeng.api.config.Actionable mode,appeng.api.config.PowerMultiplier m);}')
api('appeng.me.helpers','AENetworkProxy','''class AENetworkProxy implements appeng.api.storage.IMEMonitor {
 public boolean active=true,fail=false,reject=false;
 public long energy,simulate,modulate,visits;
 public final java.util.Map<String,Long> stock=new java.util.HashMap<>();
 public final java.util.Set<String> forbidden=new java.util.HashSet<>();
 public boolean isActive(){return active;}
 public java.util.List<appeng.api.storage.data.IAEItemStack> entries=new java.util.ArrayList<>();
 public appeng.api.storage.data.IItemList getStorageList(){return ()->entries.iterator();}
 public appeng.api.networking.storage.IStorageGrid getStorage(){return ()->this;}
 public appeng.api.networking.energy.IEnergyGrid getEnergy(){return (n,a,m)->{energy+=(long)n;return n;};}
 public appeng.api.storage.data.IAEStack extractItems(appeng.api.storage.data.IAEStack r,appeng.api.config.Actionable a,appeng.api.networking.security.BaseActionSource src) {
   boolean sim=a==appeng.api.config.Actionable.SIMULATE;
   if(sim){simulate++;if(r.getStackSize()!=Integer.MAX_VALUE)throw new AssertionError("capped");}else modulate++;
   if(fail)throw new appeng.me.GridAccessException();
   String k=((appeng.util.item.AEItemStack)r).key;
   if(src==null||forbidden.contains(k)||(!sim&&reject))return null;
   long avail=stock.getOrDefault(k,0L), take=Math.min(avail,r.getStackSize());
   if(!sim)stock.put(k,avail-take);
   if(take==0)return null;
   return appeng.util.item.AEItemStack.create(new net.minecraft.item.ItemStack(k,Math.toIntExact(take)));
 }
}''')
api('gregtech.api.util.shutdown','ShutDownReason','class ShutDownReason{}')
api('gregtech.api.util.shutdown','ShutDownReasonRegistry','class ShutDownReasonRegistry{ public static ShutDownReason CRITICAL_NONE=new ShutDownReason();}')
api('gregtech.api.recipe.check','CheckRecipeResult','record CheckRecipeResult(boolean ok){}')
api('gregtech.api.recipe.check','CheckRecipeResultRegistry','class CheckRecipeResultRegistry{public static CheckRecipeResult SUCCESSFUL=new CheckRecipeResult(true);}')
api('gregtech.api.recipe.check','SimpleCheckRecipeResult','class SimpleCheckRecipeResult{public static CheckRecipeResult ofFailurePersistOnShutdown(String s){return new CheckRecipeResult(false);}}')
api('gregtech.api.metatileentity.implementations','MTEMultiBlockBase','class MTEMultiBlockBase {public boolean stopped;public void stopMachine(gregtech.api.util.shutdown.ShutDownReason r){stopped=true;}}')
api('gregtech.api.metatileentity.implementations','MTEHatchInputBus','''class MTEHatchInputBus {
 public boolean isActive(){return proxy.active;} public int minAutoPullStackSize=1;
 public boolean allowed=true,processingRecipe,expediteRecipeCheck,autoPullItemList,justHadNewItems;
 public net.minecraft.item.ItemStack[] mInventory=new net.minecraft.item.ItemStack[34],shadowInventory=new net.minecraft.item.ItemStack[16];
 public int[] savedStackSizes=new int[16];
 public appeng.me.helpers.AENetworkProxy proxy=new appeng.me.helpers.AENetworkProxy(), gridProxy=proxy;
 public appeng.me.helpers.AENetworkProxy getProxy(){return proxy;}
 public boolean isAllowedToWork(){return allowed;}
 public int getCircuitSlot(){return 32;} public int getManualSlot(){return 33;}
 public appeng.api.networking.security.BaseActionSource source=new appeng.api.networking.security.BaseActionSource();
 public appeng.api.networking.security.BaseActionSource getRequestSource(){return source;}
 public net.minecraft.item.ItemStack func_70301_a(int n){return mInventory[n];}
 public void func_70299_a(int n,net.minecraft.item.ItemStack s){mInventory[n]=s;}
 public MTEHatchInputBus getBaseMetaTileEntity(){return this;}
 public MTEHatchInputBus getLocation(){return this;}
 public int x=131,y=20,z=241;public int getDimension(){return 182;}
}''')
