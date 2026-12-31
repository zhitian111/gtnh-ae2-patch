import appeng.api.storage.*;
import appeng.api.storage.data.*;
import appeng.api.config.*;
import appeng.api.networking.security.BaseActionSource;
import appeng.me.storage.*;
import appeng.me.helpers.AENetworkProxy;
import appeng.util.item.AEItemStack;
import appeng.util.prioitylist.IPartitionList;
import java.util.*;
import static appeng.api.storage.StorageChannel.ITEMS;
import static appeng.api.config.AccessRestriction.*;

public final class Network extends Check {
    static abstract class Storage implements IMEInventory<IAEItemStack> {
        public IAEItemStack injectItems(IAEItemStack q,Actionable m,BaseActionSource src){throw new AssertionError();}
        public StorageChannel getChannel(){return ITEMS;}
    }
    static class Cell extends Storage {
        long n=10;int sim,real;
        public IAEItemStack extractItems(IAEItemStack q,Actionable a,BaseActionSource src){
            boolean write=a==Actionable.MODULATE;
            if(write)real++;else sim++;
            long k=Math.min(q.getStackSize(),n);
            if(k==0)return null;
            if(write)n-=k;
            return q.copy().setStackSize(k);
        }
    }
    static class Bridge extends Storage {
        NetworkInventoryHandler<IAEItemStack> to;
        Bridge(NetworkInventoryHandler<IAEItemStack> to){this.to=to;}
        public IAEItemStack extractItems(IAEItemStack q,Actionable a,BaseActionSource src){return to.extractItems(q,a,src);}
    }
    static StorageBusInventoryHandler<IAEItemStack> link(NetworkInventoryHandler<IAEItemStack> to,AccessRestriction access,String key){
        var h=new StorageBusInventoryHandler<IAEItemStack>(new Bridge(to),ITEMS);
        h.setBaseAccess(access); h.setWhitelist(IncludeExclude.WHITELIST);
        h.setIsExtractFilterActive(true);
        var config=new IPartitionList<IAEItemStack>(){
            public boolean isEmpty(){return false;}
            public boolean isListed(IAEItemStack s){return ((AEItemStack)s).key.equals(key);}
            public Iterable<IAEItemStack> getItems(){return List.of();}
        };
        h.setPartitionList(config);h.setExtractPartitionList(config);return h;
    }
    static void run(String mode,boolean opt){
        var root=new NetworkInventoryHandler<IAEItemStack>(ITEMS,null);
        var middle=new NetworkInventoryHandler<IAEItemStack>(ITEMS,null);
        var local=new NetworkInventoryHandler<IAEItemStack>(ITEMS,null);
        Cell c=new Cell();
        root.addNewStorage(new MEInventoryHandler<IAEItemStack>(c,ITEMS));
        middle.addNewStorage(link(root,READ_WRITE,"dust"));
        local.addNewStorage(link(middle,mode.equals("write")?WRITE:READ,mode.equals("filtered")?"iron":"dust"));
        if(mode.equals("duplicate"))local.addNewStorage(link(middle,READ,"dust"));
        var b=bus();
        b.proxy=b.gridProxy=new AENetworkProxy(){
            @Override public IAEStack extractItems(IAEStack q,Actionable a,BaseActionSource src){
                return local.extractItems((IAEItemStack)q,a,src);
            }
        };
        b.startRecipeProcessing();
        if(mode.equals("changed"))c.n=7;
        var s=b.func_70301_a(0);
        boolean blocked=mode.equals("write")||mode.equals("filtered");
        int amount=s==null?0:s.field_77994_a;
        require(amount==(blocked?0:mode.equals("changed")?7:mode.equals("duplicate")?20:10));
        if(!blocked)s.field_77994_a-=mode.equals("duplicate")?13:4;
        Rules.end(b,!mode.equals("duplicate"));
        require(c.n==(blocked?10:mode.equals("changed")?3:mode.equals("duplicate")?0:6));
        require(c.sim==(blocked?0:(opt?1:2)*(mode.equals("duplicate")?2:1)));
        System.out.println(mode+" visible="+amount+" after="+c.n+" real="+c.real+" probes="+c.sim);
    }
    public static void main(String[]args){
        for(String m:List.of("read","write","filtered","changed","duplicate"))run(m,args[0].equals("optimized"));
    }
}
