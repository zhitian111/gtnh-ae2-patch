from pathlib import Path
def stub(path,text):
 p=Path("build/stubs",path.replace(".","/")+".java")
 p.parent.mkdir(exist_ok=True,parents=True)
 p.write_text('package '+path.rsplit('.',1)[0]+'; import appeng.api.storage.data.*; public '+text+'\n')
stub('appeng.api.AEApi','class AEApi { public static IAppEngApi instance(){return () -> new appeng.api.storage.IStorageHelper(){};} }')
stub('appeng.api.IAppEngApi','interface IAppEngApi { appeng.api.storage.IStorageHelper storage(); }')
stub('appeng.api.storage.IStorageHelper','''interface IStorageHelper {
 default IItemList createPrimitiveItemList(){return new appeng.util.item.HashBasedItemList();}
 default IItemList createItemList(){return createPrimitiveItemList();}
 default IItemList createFluidList(){return new appeng.util.item.FluidList();}
}''')
stub('appeng.api.storage.data.IAEStack','''interface IAEStack<T extends IAEStack>{
 long getStackSize(); T setStackSize(long n); void add(T s); T copy(); boolean isMeaningful();
}''')
for k in ['Item','Fluid']:
 n='IAE'+k+'Stack'
 stub('appeng.api.storage.data.'+n,'interface '+n+' extends IAEStack<'+n+'> {'+n+' copy(); void add('+n+' value);}')
stub('appeng.crafting.GTNH284AutoSnapshot','class GTNH284AutoSnapshot {public static boolean CELLS=true;}')
