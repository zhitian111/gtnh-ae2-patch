package appeng.crafting;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.MachineSource;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IItemList;
import appeng.me.cache.NetworkMonitor;
import java.util.concurrent.atomic.AtomicBoolean;

/** Experimental 695-only snapshot for automatic restocking. No live inventory is shared. */
public final class GTNH284AutoSnapshot {
    private static final String MODE = System.getProperty("gtnh284.ae2", "check");
    private static final boolean FAST = "fast".equals(MODE);
    private static final boolean CHECK = "check".equals(MODE);
    private static final AtomicBoolean LM = new AtomicBoolean();
    private static final AtomicBoolean BUS = new AtomicBoolean();

    public static final boolean CELLS = FAST && "filter".equals(System.getProperty("gtnh284.ae2.cells", "off"));
    static {
        if (CELLS) System.out.println("[AE2-284-IO] cells=filter bits=256");
    }
    private GTNH284AutoSnapshot() {}

    public static boolean tryFill(IMEMonitor<IAEItemStack> target, BaseActionSource source,
                                  IItemList<IAEItemStack> out) {
        if ((!FAST && !CHECK) || source == null || source.getClass() != MachineSource.class
                || target == null || target.getClass() != NetworkMonitor.class) return false;
        IActionHost host = ((MachineSource) source).via;
        if (host == null) return false;
        String name = host.getClass().getName();
        boolean lm = "com.glodblock.github.common.tile.TileLevelMaintainer".equals(name);
        if (!lm && !"appeng.parts.automation.PartExportBus".equals(name))
            return GTNH284Interface.fill(target, (MachineSource) source, out);
        try {
            IGridNode node = host.getActionableNode();
            IGrid grid = ((NetworkMonitor<?>) target).getGrid();
            if (node == null || grid == null || node.getGrid() != grid) return false;
        } catch (RuntimeException disconnected) {
            return false;
        }

        long start = System.nanoTime();
        int seen = 0;
        int mismatch = 0;
        for (IAEItemStack item : target.getStorageList()) {
            ++seen;
            long count = item == null ? 0 : Math.max(0L, item.getStackSize());
            if (FAST) {
                if (count > 0) out.add(item.copy());
            } else {
                // Keep the exact legacy result. Count quantity or item disagreements.
                IAEItemStack actual = target.extractItems(item, Actionable.SIMULATE, source);
                if (actual == null ? count != 0 :
                        actual.getStackSize() != count || !actual.equals(item)) ++mismatch;
                out.add(actual);
            }
        }
        if (CHECK || (lm ? LM : BUS).compareAndSet(false, true)) {
            System.out.println("[AE2-284] mode=" + MODE + " source=" + (lm ? "LM" : "ExportBus")
                    + " entries=" + seen + (CHECK ? " mismatch=" + mismatch : "")
                    + " snapshot_us=" + ((System.nanoTime() - start) / 1000L));
        }
        return true;
    }
}
