import appeng.api.networking.*;
import appeng.api.networking.security.*;
import appeng.api.storage.data.*;
import appeng.crafting.MECraftingInventory;
import appeng.me.cache.NetworkMonitor;
import appeng.parts.automation.PartExportBus;
import appeng.util.item.ItemList;
import com.glodblock.github.common.tile.TileLevelMaintainer;

public class Smoke {
    static boolean fast;
    static final int N = 1024;
    static final long T = 5000000000L;
    static final IGrid grid = new IGrid(){};
    static final IGrid other = new IGrid(){};
    static final IGridNode node = () -> grid;

    static class Stack implements IAEItemStack, Comparable<Stack> {
        final int key;
        long quantity;
        Stack(int k, long q) { key = k; quantity = q; }
        public long getStackSize() { return quantity; }
        public boolean isMeaningful() { return true; } // also simulate craft-only entries
        public void decStackSize(long by) { quantity -= by; }
        public Stack copy() { return new Stack(key, quantity); }
        public int compareTo(Stack o) { return Integer.compare(key, o.key); }
        public int hashCode() { return key; }
        public boolean equals(Object o) { return o instanceof Stack s && key == s.key; }
    }
    static void require(boolean value, String msg) {
        if (!value) throw new AssertionError(msg);
    }

    static void run(String tag, NetworkMonitor monitor, BaseActionSource source, boolean eligible, boolean restricted) {
        verify(tag, monitor, source, restricted, fast && eligible ? 0 : 2*N);
    }

    static void verify(String tag, NetworkMonitor monitor, BaseActionSource source, boolean restricted, int calls) {
        monitor.calls = 0;
        monitor.restrict = restricted;
        monitor.grid = grid;
        monitor.data = new ItemList();
        for (int i=0; i<N; i++) monitor.data.add(new Stack(i, i==0 ? 0 : T+i));
        MECraftingInventory a = new MECraftingInventory(monitor, source, true, false, true);
        MECraftingInventory b = new MECraftingInventory(monitor, source, false, false, false);
        boolean direct = calls == 0;
        require(monitor.calls == calls, tag+" SIMULATE calls="+monitor.calls);
        for (int i=0; i<N; i++) {
            Stack id = new Stack(i, 0);
            IAEItemStack aa = a.getItemList().findPrecise(id);
            IAEItemStack bb = b.getItemList().findPrecise(id);
            if (i==0 || (i==1 && restricted && !direct)) {
                require(aa==null && bb==null,tag+" empty/inaccessible item");
                continue;
            }
            require(aa != bb && aa != null && bb != null, tag+" aliasing");
            long expected = restricted && !direct && i==2 ? 12 : T+i;
            require(aa.getStackSize()==expected && bb.getStackSize()==expected,tag+" quantity");
            aa.decStackSize(1);
            require(bb.getStackSize()==expected,tag+" cache sharing");
            require(monitor.data.findPrecise(id).getStackSize()==T+i,tag+" changed live inventory");
        }
        System.out.println("PASS " + tag + " calls=" + monitor.calls);
    }
    public static void main(String[] args) {
        fast = "fast".equals(args[0]);
        var lm = new MachineSource(new TileLevelMaintainer(node));
        var eb = new MachineSource(new PartExportBus(node));
        run("level",new NetworkMonitor(),lm,true,false);
        run("export",new NetworkMonitor(),eb,true,false);
        run("player",new NetworkMonitor(),new PlayerSource(null,null),false,true);
        run("other-grid",new NetworkMonitor(),new MachineSource(new PartExportBus(()->other)),false,true);
        run("unloaded",new NetworkMonitor(),new MachineSource(new TileLevelMaintainer(null)),false,true);
        run("unknown-host",new NetworkMonitor(),new MachineSource(()->node),false,true);
        run("unknown-monitor",new NetworkMonitor(){},lm,false,true);
        run("no-source",new NetworkMonitor(),null,false,true);
        run("subclass",new NetworkMonitor(),new MachineSource(new PartExportBus(node)){},false,true);
        // This case deliberately documents the fast-mode risk on restricted storage.
        run("restricted-model",new NetworkMonitor(),lm,true,true);
    }
}
