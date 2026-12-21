import appeng.api.networking.*;
import appeng.api.networking.security.*;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.util.DimensionalCoord;
import appeng.helpers.MultiCraftingTracker;
import appeng.crafting.v2.CraftingContext;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.util.item.ItemList;
import appeng.me.cache.CraftingGridCache;
import appeng.me.cache.NetworkMonitor;
import appeng.tile.misc.TileInterface;
import appeng.util.InventoryAdaptor;


/** Exercise the pinned jar's actual tracker and the same action source used by DualityInterface. */
public class Tracker extends Smoke {
    static final TileInterface host = new TileInterface(node);
    static final MachineSource source = new MachineSource(host);
    static final InventoryAdaptor room = new InventoryAdaptor();
    static final Stack request = new Stack(2, 1);
    static final String here = "0,100,64,200";
    static boolean guard;
    static boolean call(MultiCraftingTracker tracker, CraftingGridCache gridCache, BaseActionSource who) {
        return tracker.handleCrafting(1, 61, request, room, null, grid, gridCache, who);
    }
    static void attempt(String name, BaseActionSource who, CraftingGridCache cache, boolean skip) {
        int starts=cache.starts;
        require(!call(new MultiCraftingTracker(host,9),cache,who),name+" new job result");
        require(cache.starts==starts+(skip?0:1),name+" start count="+cache.starts);
        require(request.getStackSize()==1,name+" input modified");
    }
    static void preflight() {
        CraftingGridCache c = new CraftingGridCache();
        attempt("no matching NBT pattern",source,c,guard);
        var t=new MultiCraftingTracker(host,9);
        if(guard) {
            int starts=c.starts;
            for(int i=0;i<100;i++)call(t,c,source);
            require(c.starts==starts,"failed attempts must not start plans");
        }
        c.pattern=true;
        int starts=c.starts;
        call(t,c,source);
        require(c.starts==starts+1&&c.last==61,"newly available pattern");
        // Unpublishing the pattern must not drop an existing future, submission or link.
        c.pattern=false;
        call(t,c,source);
        require(c.starts==starts+1,"pending job restarted");
        c.future.complete(null);
        call(t,c,source);
        require(c.submits==0&&c.starts==starts+1,"null job result");
        var t2=new MultiCraftingTracker(host,9);
        c.emit=true;
        call(t2,c,source);
        require(c.starts==starts+2,"emitter");
        c.emit=false;
        c.finish();
        require(call(t2,c,source)&&c.submits==1,"finished job submitted");
        call(t2,c,source);
        require(c.starts==starts+2,"linked job restarted");
        c.broken=true;
        attempt("cache error",source,c,false);
        c.broken=false;
        attempt("unknown cache",source,new CraftingGridCache(){},false);
        attempt("player",new PlayerSource(null,null),c,false);
        attempt("wrapped",new MachineSource(host){},c,false);
        attempt("other class",new MachineSource(()->node),c,false);
        attempt("other network",new MachineSource(new TileInterface(()->other)),c,false);
        attempt("disconnected",new MachineSource(new TileInterface(null)),c,false);
        attempt("unknown location",new MachineSource(new TileInterface(()->grid){ }),c,false);
        IGridNode outside=new IGridNode(){
            public IGrid getGrid(){return grid;}
            public IGridBlock getGridBlock(){return ()->new DimensionalCoord(0,101,64,200);}
        };
        attempt("neighbor",new MachineSource(new TileInterface(outside)),c,false);
        IGridNode inactive=new IGridNode(){
            public IGrid getGrid(){return grid;}
            public boolean isActive(){return false;}
        };
        attempt("inactive",new MachineSource(new TileInterface(inactive)),c,false);
        IGridNode degraded=new IGridNode(){
            public IGrid getGrid(){return grid;}
            public IGridBlock getGridBlock(){return ()->null;}
        };
        attempt("no address",new MachineSource(new TileInterface(degraded)),c,false);
        int seen = c.queries;
        int prior = c.starts;
        room.full=true;
        call(new MultiCraftingTracker(host,9),c,source);
        require(c.queries==seen && c.starts==prior,"full inventory should do nothing");
        room.full=false;
        System.out.println("PASS preflight guard="+guard+" including pending, link, tagged request, emitter and neighbor");
    }
    public static void main(String[] args) {
        guard=args[0].equals("guard")||args[0].equals("pair");
        preflight();
        fast=!args[0].equals("original")&&!args[0].equals("global-off")&&!args[0].equals("global-check");
        boolean accelerated="pair".equals(args[0]);
        NetworkMonitor live=new NetworkMonitor();
        verify("interface-first",live,source,false,2*N);
        verify("same-monitor",live,source,false,2*N);
        verify("another-source",live,new MachineSource(host),false,2*N);
        verify("another-monitor",new NetworkMonitor(),source,false,2*N);
        verify("neighbor",live,new MachineSource(new TileInterface(new IGridNode(){
            public IGrid getGrid(){return grid;}
            public IGridBlock getGridBlock(){return ()->new DimensionalCoord(0,101,64,200);}
        })),false,2*N);
        verify("different-grid",live,new MachineSource(new TileInterface(()->other)),true,2*N);
        // Two restricted items. One cannot be extracted and the other gives only 12.
        NetworkMonitor limited=new NetworkMonitor();
        verify("restricted-at-start",limited,source,true,2*N);
        verify("restricted-again",limited,source,true,2*N);
        exerciseContext(accelerated);
        System.out.println("PASS interface-snapshot restricted and context changes");
    }

    static class TestGrid implements IGrid {
        NetworkMonitor primary,secondary;
        boolean second;
        public <T extends IGridCache> T getCache(Class<T> type){
            if(type==ICraftingGrid.class) return type.cast(new CraftingGridCache());
            if(type==IStorageGrid.class) return type.cast((IStorageGrid)()->{
                second=!second;
                return second?primary:secondary;
            });
            throw new AssertionError();
        }
    }
    static NetworkMonitor inventory(IGrid g,long amount){
        var monitor=new NetworkMonitor();
        monitor.grid=g;
        monitor.data=new ItemList();
        for(int i=0;i<N;i++) monitor.data.add(new Stack(i,i==0?0:amount+i));
        return monitor;
    }

    static void exerciseContext(boolean paired) {
        var g=new TestGrid();
        var m=inventory(g,T);
        g.primary=g.secondary=m;
        var s=new MachineSource(new TileInterface(()->g));
        for(boolean restrict : new boolean[]{false,true,false}){
            m.restrict=restrict;
            m.calls=0;
            var ctx=new CraftingContext(null,g,s);
            require(m.calls==(paired?1:2)*N,"context calls="+m.calls);
            var a=ctx.itemModel.getItemList();
            var b=ctx.availableCache.getItemList();
            require(a!=b,"shared list");
            for(int i=0;i<N;i++) {
                var id = new Stack(i,0);
                var x=a.findPrecise(id);
                var y=b.findPrecise(id);
                if(i==0||i==1&&restrict){
                    require(x==null&&y==null,"zero or denied");
                }else{
                    long expect=i==2&&restrict?12:T+i;
                    require(x!=null&&y!=null&&x!=y&&x.getStackSize()==expect&&y.getStackSize()==expect,"context amount");
                    x.decStackSize(1);
                    require(y.getStackSize()==expect&&m.data.findPrecise(id).getStackSize()==T+i,"aliasing");
                }
            }
        }
        System.out.println("PASS same-job calls="+m.calls+" allow/deny/allow");
        m.calls=0;
        g.secondary=inventory(g,2*T);
        var changed=new CraftingContext(null,g,s);
        require(m.calls==N&&g.secondary.calls==N,"monitor switch");
        require(changed.availableCache.getItemList().findPrecise(new Stack(2,0)).getStackSize()==2*T+2,"new monitor ignored");
        g.secondary=m;
        m.calls=0;
        new CraftingContext(null,g,new PlayerSource(null,null));
        require(m.calls==2*N,"player");
        m.calls=0;
        new CraftingContext(null,g,new MachineSource(new TileInterface(()->other)));
        require(m.calls==2*N,"unrelated network");
        m.calls=0;
        new CraftingContext(null,g,new MachineSource(new appeng.parts.automation.PartExportBus(()->g)));
        require(m.calls==(fast?0:2*N),"existing export behavior");
    }
}
