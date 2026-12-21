import appeng.api.networking.*;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.security.*;
import appeng.crafting.v2.CraftingContext;
import appeng.helpers.MultiCraftingTracker;
import appeng.me.cache.CraftingGridCache;
import appeng.parts.misc.PartInterface;
import appeng.tile.misc.TileInterface;
import com.glodblock.github.common.parts.PartFluidInterface;
import com.glodblock.github.common.parts.PartFluidP2PInterface;
import com.glodblock.github.common.tile.TileFluidInterface;
import static net.minecraftforge.common.util.ForgeDirection.*;

/** Keep the actual tracker, tunnel collection and two-model constructor on every path. */
public final class Interfaces extends Tracker {
    static final TestGrid net=new TestGrid();
    static final IGridNode active=()->net;
    static String mode;
    static int cases;
    static boolean doCall(MultiCraftingTracker t, CraftingGridCache c, MachineSource s) {
        return t.handleCrafting(1,61,request,room,null,net,c,s);
    }
    static void probe(String name, IActionHost h, boolean selected) {
        boolean skip=selected && (mode.equals("guard") || mode.equals("pair"));
        boolean pair=selected && mode.equals("pair");
        var s=new MachineSource(h);
        var c=new CraftingGridCache();
        var t=new MultiCraftingTracker((ICraftingRequester)h,9);
        require(!doCall(t,c,s),name+" return value");
        require(c.starts==(skip?0:1),name+" missing pattern, starts="+c.starts);
        t=new MultiCraftingTracker((ICraftingRequester)h,9);
        c.pattern=true;
        int base=c.starts;
        doCall(t,c,s);
        require(c.starts==base+1&&c.last==61,name+" pattern");
        c.pattern=false;
        doCall(t,c,s);
        require(c.starts==base+1,name+" pending");
        c.finish();
        require(doCall(t,c,s)&&c.submits==1,name+" submission");
        doCall(t,c,s);
        require(c.starts==base+1,name+" link");
        c.emit=true;
        doCall(new MultiCraftingTracker((ICraftingRequester)h,9),c,s);
        require(c.starts==base+2,name+" emitter");
        var m=inventory(net,T);
        net.primary=net.secondary=m;
        for(boolean limited:new boolean[]{true,false,true}) {
            m.calls=0;
            m.restrict=limited;
            var context=new CraftingContext(null,net,s);
            require(m.calls==(pair?N:N*2),name+" calls="+m.calls);
            var a=context.itemModel.getItemList();
            var b=context.availableCache.getItemList();
            var key=new Stack(2,0);
            long qty=limited?12:T+2;
            require((a.findPrecise(new Stack(1,0))==null)==limited,name+" denied");
            require((b.findPrecise(new Stack(1,0))==null)==limited,name+" denied 2");
            require(a.findPrecise(key).getStackSize()==qty,name+" partial");
            a.findPrecise(key).decStackSize(1);
            require(b.findPrecise(key).getStackSize()==qty && m.data.findPrecise(key).getStackSize()==T+2,name+" isolation");
        }
        cases++;
    }
    public static void main(String[] args) {
        mode=args[0];
        var input=new PartFluidP2PInterface(active,UP);
        var output=new PartFluidP2PInterface(active,DOWN);
        input.input=output.input=input;
        input.freq=output.freq=9000000001L;
        input.outputs.add(output);
        output.output=true;
        probe("ordinary panel",new PartInterface(active,NORTH),true);
        probe("combined block",new TileFluidInterface(active),true);
        probe("combined panel",new PartFluidInterface(active,SOUTH),true);
        probe("P2P input",input,true);
        probe("P2P output",output,true);
        probe("ordinary block not selected",new TileInterface(active),false);
        probe("opposite side",new PartInterface(active,SOUTH),false);
        probe("wrong part",new PartFluidInterface(active,NORTH),false);
        probe("unknown side",new PartFluidInterface(active,UNKNOWN),false);
        probe("no side",new PartInterface(active,null),false);
        probe("subclass",new TileFluidInterface(active){},false);
        probe("other grid",new PartFluidInterface(()->other,SOUTH),false);
        probe("no node",new TileFluidInterface(null),false);
        var inactive=new IGridNode(){public IGrid getGrid(){return net;} public boolean isActive(){return false;}};
        probe("inactive",new PartInterface(inactive,NORTH),false);
        output.side=UP;
        probe("role changed",output,false);
        output.side=DOWN;
        input.freq=output.freq=9000000002L;
        probe("retuned",output,false);
        input.freq=output.freq=9000000001L;
        input.outputs.clear();
        probe("no output",input,false);
        probe("stale endpoint",output,false);
        input.outputs.add(output);
        input.broken=true;
        probe("grid exception",output,false);
        input.broken=false;
        input.node=inactive;
        probe("input offline",output,false);
        input.node=active;
        output.node=()->other;
        probe("split grid",input,false);
        output.node=active;
        output.input=null;
        probe("disconnected",output,false);
        output.input=input;
        probe("rejoined",output,true);
        System.out.println("PASS interfaces "+mode+" cases="+cases);
    }
}
