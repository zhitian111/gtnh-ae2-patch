import appeng.api.storage.*;
import appeng.api.storage.data.*;
import appeng.api.config.*;
import appeng.api.networking.security.BaseActionSource;
import appeng.me.storage.*;
import appeng.util.item.*;
import appeng.util.prioitylist.IPartitionList;
import java.util.*;
import static appeng.api.storage.StorageChannel.ITEMS;

public class FocusTest {
    static long copies;
    static int pass;
    static class K implements IAEItemStack {
        int key; long n;
        K(int k,long v){key=k;n=v;}
        public boolean equals(Object x){return x instanceof K v && v.key==key;}
        public int hashCode(){return key%251;}
        public long getStackSize(){return n;}
        public K setStackSize(long v){n=v;return this;}
        public boolean isMeaningful(){return n!=0;}
        public K copy(){copies++; return new K(key,n);}
        public void add(IAEItemStack s){n+=s.getStackSize();}
    }
    static class Cell implements IMEInventory<IAEItemStack> {
        int size; long qty=7000000000L;
        Cell(int n){size=n;}
        public StorageChannel getChannel(){return ITEMS;}
        public IAEItemStack extractItems(IAEItemStack i,Actionable a,BaseActionSource s){throw new AssertionError();}
        public IAEItemStack injectItems(IAEItemStack i,Actionable a,BaseActionSource s){throw new AssertionError();}
        public IItemList<IAEItemStack> getAvailableItems(IItemList<IAEItemStack> dest,int id){
            for(int i=0;i<size;i++)dest.add(new K(i,qty+i));
            return dest;
        }
    }
    static class Net extends NetworkInventoryHandler<IAEItemStack>{
        Net(){super(ITEMS,null);}
        void add(Cell c){addNewStorage(new MEInventoryHandler<>(c,ITEMS));}
        void link(Net other, AccessRestriction access,int only){
            var h=new StorageBusInventoryHandler<IAEItemStack>(other,ITEMS);
            h.setBaseAccess(access);
            if(only>=0){
                h.setWhitelist(IncludeExclude.WHITELIST);
                h.setIsExtractFilterActive(true);
                var f=new IPartitionList<IAEItemStack>(){
                    public boolean isEmpty(){return false;}
                    public boolean isListed(IAEItemStack k){return ((K)k).key==only;}
                    public Iterable<IAEItemStack> getItems(){return List.of();}
                };
                h.setPartitionList(f);h.setExtractPartitionList(f);
            }
            addNewStorage(h);
        }
    }
    static void check(boolean b){if(!b)throw new AssertionError();}
    static long query(Net net,int k,boolean opt){
        var q=new K(k,1);
        IAEStack r=opt? appeng.me.storage.Focus.query(net,q,++pass):net.getAvailableItem(q,++pass);
        return r==null?0:r.getStackSize();
    }
    public static void main(String[] args) throws Exception {
        boolean opt=Boolean.parseBoolean(args[0]);
        for(int mode=0;mode<5;mode++){
            var a=new Net();var b=new Net();var c=new Net();
            var cell=new Cell(512); c.add(cell);b.add(new Cell(40));a.add(new Cell(80));
            a.link(b,mode==1?AccessRestriction.WRITE:AccessRestriction.READ,mode==2?23:-1);
            b.link(c,AccessRestriction.READ,-1);
            if(mode==3)a.link(c,AccessRestriction.READ,-1);
            if(mode==4)c.link(a,AccessRestriction.READ,-1);
            long oldCopies=0,newCopies=0;
            for(int k:new int[]{4,23,80,250,256,511,512,800}){
                cell.qty++;
                copies=0; long expected=query(a,k,false);oldCopies+=copies;
                copies=0; long got=query(a,k,opt);newCopies+=copies;
                if(got!=expected)throw new AssertionError(mode+" key "+k+" "+expected+" != "+got);
                if(mode==0&&k==511)check(got==cell.qty+511);
                if(mode==1&&k==511)check(got==0);
                var all=a.getAvailableItems(new HashBasedItemList(),++pass);
                if(mode==0)check(all.size()==512);
            }
            System.out.println("layout="+mode+" copies="+oldCopies+" -> "+newCopies);
            if(mode==0 && opt)check(newCopies<oldCopies/2);
        }
    }
}
