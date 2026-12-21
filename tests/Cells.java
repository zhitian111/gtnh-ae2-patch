import appeng.util.item.HashBasedItemList;
import appeng.api.storage.data.*;
import java.util.*;

public class Cells extends Smoke {
    static class Key extends Stack {
        int hash;
        long pending; boolean craft;
        Key(int k,int h,long q){super(k,q);hash=h;}
        public int hashCode(){return hash;}
        public Key copy(){Key k=new Key(key,hash,quantity);k.craft=craft;k.pending=pending;return k;}
        public Key setCountRequestable(long n){pending=n;return this;}
        public long getCountRequestable(){return pending;}
        public Key setCraftable(boolean b){craft=b;return this;}
        public boolean isMeaningful(){return quantity>0||pending>0||craft;}
        public void incStackSize(long by){quantity+=by;}
        public void add(IAEItemStack i){quantity+=i.getStackSize();}
        public Key reset(){quantity=0;pending=0;craft=false;return this;}
    }
    static int hash(int k){return k%13==2?7:Integer.rotateLeft(k*0x9e3779b9,k%31);}
    static class CountSet extends it.unimi.dsi.fastutil.objects.ObjectOpenHashSet<IAEItemStack> {
        int calls;
        @Override public IAEItemStack get(Object o) {++calls;return super.get(o);}
    }
    static void misses() throws Exception {
        var test=new HashBasedItemList();
        var set=new CountSet();
        var f=HashBasedItemList.class.getDeclaredField("records");
        f.setAccessible(true);
        f.set(test,set);
        for(int i=0;i<63;i++)test.add(new Key(i,hash(i),1));
        set.calls=0;
        for(int i=63;i<4160;i++)require(test.findPrecise(new Key(i,hash(i),1))==null,"false positive");
        boolean active="fast".equals(System.getProperty("gtnh284.ae2"))&&"filter".equals(System.getProperty("gtnh284.ae2.cells"));
        require(active ? set.calls < 1600 : set.calls==4097,"negative filter probes="+set.calls);
        System.out.println("PASS misses candidates=4097 hash lookups="+set.calls);
    }
    static void run(){
        HashBasedItemList special=new HashBasedItemList();
        Key q1=new Key(1,7,100), q2=new Key(2,7,200);
        special.addCrafting(q1);
        special.addRequestable(q2.setCountRequestable(T));
        require(((Key)special.findPrecise(q1)).craft && special.findPrecise(q2).getCountRequestable()==T,"same hash craft and request");
        special.resetStatus();
        require(special.isEmpty(),"reset");
        special.addStorage(q2);
        require(special.findPrecise(q1)==null && special.findPrecise(q2).getStackSize()==200,"reset and reinsert");
        HashBasedItemList l=new HashBasedItemList();
        require(l.findPrecise((IAEItemStack)null)==null,"null");
        Map<Integer,Long> expected=new HashMap<>();
        Random r=new Random(284);
        for(int j=0;j<20000;j++){
            int k=r.nextInt(1500);
            long n=T+j;
            var in=new Key(k,hash(k),n);
            if(j%4==0){
                if(j%8==0)l.add(in);else l.addStorage(in);
                expected.merge(k,n,Long::sum);
                in.decStackSize(n);
            }
            var found=l.findPrecise(in);
            require((found==null)==!expected.containsKey(k),"missing "+k);
            if(found!=null)require(found.getStackSize()==expected.get(k),"quantity");
        }
        for(int i=0;i<1500;i++) {
            var q=new Key(i,hash(i),1);
            var x=l.findPrecise(q);
            require((x==null)==!expected.containsKey(i),"lost on grow");
            if(x!=null)x.decStackSize(x.getStackSize());
        }
        for(var ignored:l)throw new AssertionError("zero after removal");
        require(l.size()==0,"cleanup");
        for(int j=0;j<1500;j++){
            Key k=new Key(j,hash(j),T);
            l.add(k);
            require(l.findPrecise(k).getStackSize()==T,"refill");
        }
        System.out.println("PASS cells 20000 randomized insert/lookup, collisions, removal, refill, >32-bit");
    }
    static class BenchKey extends Stack {
        final int code;
        BenchKey(int k){super(k,T);code=((k%37+1)<<16)|(k/37);}
        public int hashCode(){return code;}
        public void add(IAEItemStack i){quantity+=i.getStackSize();}
        public BenchKey copy(){return new BenchKey(key);}
    }
    static volatile long sink;
    static void bench(){
        HashBasedItemList[] cells=new HashBasedItemList[3810];
        Random r=new Random(284);
        for(int j=0;j<cells.length;j++){
            cells[j]=new HashBasedItemList();
            if(j<1853)while(cells[j].size()<(j<1700?60:33)) cells[j].add(new BenchKey(r.nextInt(1341)));
        }
        Collections.shuffle(Arrays.asList(cells),r);
        var queries=new BenchKey[1024];
        for(int j=0;j<queries.length;j++)queries[j]=new BenchKey(r.nextInt(2700));
        long[] times=new long[7];
        for(int j=-5;j<times.length;j++){
            long hits=0;long start=System.nanoTime();
            for(var q:queries)for(var cell:cells)if(cell.findPrecise(q)!=null)++hits;
            long took=System.nanoTime()-start;
            sink=hits;
            if(j>=0)times[j]=took;
        }
        Arrays.sort(times);
        System.out.println("BENCH cells=3810 mixed queries=1024 hits="+sink+" median_us_per_query="+times[3]/1024000.0);
    }
    public static void main(String[] args) {
        if(args[0].equals("bench"))bench();else {run();try{misses();}catch(Exception e){throw new AssertionError(e);}}
    }
}
