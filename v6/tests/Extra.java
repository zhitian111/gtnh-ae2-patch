import appeng.api.storage.*;
import appeng.api.storage.data.*;
import appeng.api.config.*;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.storage.IBaseMonitor;
import appeng.me.storage.*;
import appeng.me.cache.NetworkMonitor;
import appeng.util.item.*;
import java.util.*;
import static appeng.api.storage.StorageChannel.*;

public class Extra extends FocusTest {
    static class Fluid implements IAEFluidStack {
        int k; long amount;
        Fluid(int key,long n){k=key;amount=n;}
        public int hashCode(){return k%3;}
        public boolean equals(Object o){return o instanceof Fluid f&&f.k==k;}
        public void add(IAEFluidStack a){amount+=a.getStackSize();}
        public Fluid setStackSize(long n){amount=n;return this;}
        public long getStackSize(){return amount;}
        public boolean isMeaningful(){return amount!=0;}
        public Fluid copy(){return new Fluid(k,amount);}
    }
    static class Tank implements IMEInventory<IAEFluidStack>{
        public StorageChannel getChannel(){return FLUIDS;}
        public IAEFluidStack extractItems(IAEFluidStack i,Actionable a,BaseActionSource s){throw new AssertionError();}
        public IAEFluidStack injectItems(IAEFluidStack i,Actionable a,BaseActionSource s){throw new AssertionError();}
        public IItemList<IAEFluidStack> getAvailableItems(IItemList<IAEFluidStack> d,int id){
            for(int i=0;i<90;i++)d.add(new Fluid(i,3000000000L+i));return d;
        }
    }
    static void fluids(){
        var a=new NetworkInventoryHandler<IAEFluidStack>(FLUIDS,null);
        var b=new NetworkInventoryHandler<IAEFluidStack>(FLUIDS,null);
        b.addNewStorage(new MEInventoryHandler<>(new Tank(),FLUIDS));
        a.addNewStorage(new StorageBusInventoryHandler<>(b,FLUIDS));
        for(int k=0;k<100;k++){
            var q=new Fluid(k,1);
            var stock=a.getAvailableItem(q,++pass);
            var r=Focus.query(a,q,++pass);
            check(k>=90?stock==null&&r==null:r.getStackSize()==stock.getStackSize()&&r.getStackSize()==3000000000L+k);
        }
        System.out.println("PASS fluid collisions/hit/miss, 64-bit quantities");
    }
    static class Listener implements IMEMonitorHandlerReceiver<IAEItemStack>{
        int calls; boolean valid=true;
        public boolean isValid(Object x){return valid;}
        public void postChange(IBaseMonitor<IAEItemStack> m,Iterable<IAEItemStack> values,BaseActionSource src){calls++;}
        public void onListUpdate(){}
    }
    static void notifications() throws Exception {
        var a=new NetworkMonitor<IAEItemStack>(null,ITEMS);
        var field=NetworkMonitor.class.getDeclaredField("hasChanged");
        field.setAccessible(true);field.setBoolean(a,false);
        var notify=NetworkMonitor.class.getDeclaredMethod("notifyListenersOfChange",Iterable.class,BaseActionSource.class);
        notify.setAccessible(true);
        var values=List.of(new K(1,2));
        notify.invoke(a,values,null);check(field.getBoolean(a));
        Listener l=new Listener(); a.addListener(l,new Object());
        notify.invoke(a,values,null);check(l.calls==1);
        l.valid=false;notify.invoke(a,values,null);
        l.valid=true;notify.invoke(a,values,null);check(l.calls==1);
        System.out.println("PASS invalidation without listeners, callbacks and invalid removal");
    }
    public static void main(String[] args)throws Exception{
        fluids();notifications();
        var n=new Net(){
            public IAEItemStack getAvailableItem(IAEItemStack q,int id){
                var list=new HashBasedItemList();list.add(q);list.add(new K(2,3));
                check(Focus.entries(list,list,id+1).hasNext());
                var it=Focus.entries(list,list,id+1);check(it.hasNext());it.next();check(it.hasNext());it.next();
                throw new IllegalStateException("test");
            }
        };
        try{Focus.query(n,new K(0,1),123);throw new AssertionError();}catch(IllegalStateException e){check("test".equals(e.getMessage()));}
        var list=new HashBasedItemList();list.add(new K(2,3));
        check(Focus.entries(list,list,123).hasNext());
        System.out.println("PASS pass isolation and exception cleanup");
    }
}
