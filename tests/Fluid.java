import appeng.api.networking.*;
import appeng.api.networking.security.*;
import appeng.crafting.v2.CraftingContext;
import appeng.me.cache.CraftingGridCache;
import appeng.helpers.MultiCraftingTracker;
import com.glodblock.github.common.parts.PartFluidExportBus;
import net.minecraftforge.common.util.ForgeDirection;

public class Fluid extends Tracker {
    public static void main(String[] args) {
        boolean active=args[0].equals("pair");
        TestGrid g=new TestGrid();
        var m=inventory(g,T);
        g.primary=g.secondary=m;
        var bus=new PartFluidExportBus(()->g,ForgeDirection.SOUTH);
        MachineSource who=new MachineSource(bus);
        var cache=new CraftingGridCache();
        var tracker=new MultiCraftingTracker(bus,9);
        call(tracker,cache,who);
        require(cache.starts==1,"no fluid plans may be silently dropped");
        call(tracker,cache,who);
        require(cache.starts==1,"duplicate future");
        cache.finish();
        require(call(tracker,cache,who)&&cache.submits==1,"submit");
        for(boolean limited:new boolean[]{false,true,false}){
            m.restrict=limited;
            m.calls=0;
            var ctx=new CraftingContext(null,g,who);
            var a=ctx.itemModel.getItemList();
            var b=ctx.availableCache.getItemList();
            require(a!=b,"shared inventory");
            for(int i=0;i<N;i++){
                var key=new Stack(i,0);
                var x=a.findPrecise(key);
                var y=b.findPrecise(key);
                if(i==0||limited&&i==1){require(x==null&&y==null,"denied"); continue;}
                long count=limited&&i==2?12:T+i;
                require(x!=null&&y!=null&&x!=y&&x.getStackSize()==count&&y.getStackSize()==count,"limits");
                x.decStackSize(1);
                require(y.getStackSize()==count&&m.data.findPrecise(key).getStackSize()==T+i,"write through");
            }
            require(m.calls==(active?N:2*N),"fluid simulation count expected="+(active?N:2*N)+" actual="+m.calls);
        }
        m.calls=0;
        g.secondary=inventory(g,2*T);
        var changed=new CraftingContext(null,g,who);
        require(m.calls==N&&g.secondary.calls==N,"changed monitor");
        require(changed.availableCache.getItemList().findPrecise(new Stack(2,0)).getStackSize()==2*T+2,"ignored monitor");
        g.secondary=m;
        for(BaseActionSource invalid:new BaseActionSource[]{new PlayerSource(null,null),new MachineSource(bus){},
                new MachineSource(new PartFluidExportBus(()->other,ForgeDirection.NORTH)),new MachineSource(new PartFluidExportBus(null,ForgeDirection.NORTH)),
                new MachineSource(new PartFluidExportBus(new IGridNode(){public IGrid getGrid(){return g;}public boolean isActive(){return false;}},ForgeDirection.NORTH))}){
            m.calls=0;
            new CraftingContext(null,g,invalid);
            require(m.calls==2*N,"unsafe reuse");
        }
        System.out.println("PASS fluid "+args[0]+" same-monitor calls="+(active?N:2*N)+" limited / restored / moved / inactive / pending / submit");
    }
}
