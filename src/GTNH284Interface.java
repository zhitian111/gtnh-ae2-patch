package appeng.crafting;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.security.MachineSource;
import appeng.api.networking.security.IActionHost;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IItemList;
import appeng.api.util.DimensionalCoord;
import appeng.me.cache.NetworkMonitor;
import appeng.me.GridAccessException;
import appeng.parts.AEBasePart;
import appeng.parts.p2p.PartP2PTunnel;
import net.minecraftforge.common.util.ForgeDirection;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** AE2 695 and AE2FC 1.4.120 item-side interface planning. No job, item or world is retained. */
public final class GTNH284Interface {
    private static final String GLOBAL = System.getProperty("gtnh284.ae2", "check");
    private static final String MODE = System.getProperty("gtnh284.ae2.iface", "check");
    private static final String AT = System.getProperty("gtnh284.ae2.iface.at", "");
    private static final Set<String> SELECTED = new HashSet<>(Arrays.asList(AT.split("[+]", -1)));
    private static final Set<String> SKIPS = ConcurrentHashMap.newKeySet();
    private static final Set<String> PAIRS = ConcurrentHashMap.newKeySet();
    private static final boolean ENABLED = ("fast".equals(GLOBAL) || "check".equals(GLOBAL))
            && ("check".equals(MODE) || "guard".equals(MODE) || "pair".equals(MODE));
    private static final boolean APPLY = ENABLED && "fast".equals(GLOBAL)
            && !"check".equals(MODE) && !AT.isEmpty();
    private static final boolean PAIR = APPLY && "pair".equals(MODE);

    // A fluid export bus asks for a fluid-drop item recipe. Never suppress the job.
    private static final boolean FLUID_PAIR = "fast".equals(GLOBAL)
            && "pair".equals(System.getProperty("gtnh284.ae2.fluidBus", "off"));
    private static final java.util.concurrent.atomic.AtomicBoolean FLUID_LOG =
            new java.util.concurrent.atomic.AtomicBoolean();

    private GTNH284Interface() {}

    private static boolean live(IGridNode n, IGrid g) {
        return n != null && n.getGrid() == g && n.isActive();
    }

    // Recheck the actual P2P mapping on every call. Do not infer a connection from frequency alone.
    private static boolean linked(PartP2PTunnel<?> endpoint, IGrid g, long frequency) {
        if (frequency == 0) return false;
        PartP2PTunnel<?> input = endpoint.getInput();
        if (input == null || input.getClass() != endpoint.getClass() || input.isOutput()
                || input.getFrequency() != frequency || !live(input.getActionableNode(), g)
                || (endpoint.isOutput() ? input == endpoint : input != endpoint)) return false;
        try {
            for (PartP2PTunnel<?> out : input.getOutputs()) {
                if (out == null || out.getClass() != input.getClass() || !out.isOutput()) continue;
                if (endpoint != input && out != endpoint) continue;
                if (out.getFrequency() == frequency && live(out.getActionableNode(), g)
                        && out.getInput() == input) return true;
            }
        } catch (GridAccessException disconnected) {
            return false;
        }
        return false;
    }

    // No AE2FC class references: the base AE2 jar can load even when the add-on is absent.
    // A bare position is reserved for the original full block. A cable can carry several parts.
    private static String location(MachineSource source, IGrid g) {
        if (source.via == null || g == null) return null;
        String suffix;
        boolean p2p = false;
        switch (source.via.getClass().getName()) {
            case "appeng.tile.misc.TileInterface": suffix = ""; break;
            case "com.glodblock.github.common.tile.TileFluidInterface": suffix = ",dual"; break;
            case "appeng.parts.misc.PartInterface": suffix = ",part"; break;
            case "com.glodblock.github.common.parts.PartFluidInterface": suffix = ",dual-part"; break;
            case "com.glodblock.github.common.parts.PartFluidP2PInterface":
                suffix = ",dual-p2p";
                p2p = true;
                break;
            default: return null;
        }
        IGridNode n = source.via.getActionableNode();
        if (!live(n, g)) return null;
        DimensionalCoord p = n.getGridBlock().getLocation();
        if (p == null) return null;
        String key = p.getDimension() + "," + p.x + "," + p.y + "," + p.z + suffix;
        if (!suffix.isEmpty() && !suffix.equals(",dual")) {
            if (!(source.via instanceof AEBasePart)) return null;
            ForgeDirection side = ((AEBasePart) source.via).getSide();
            if (side == null || side == ForgeDirection.UNKNOWN) return null;
            key += "," + side.name();
        }
        if (p2p) {
            if (!(source.via instanceof PartP2PTunnel)) return null;
            PartP2PTunnel<?> tunnel = (PartP2PTunnel<?>) source.via;
            long freq = tunnel.getFrequency();
            key += (tunnel.isOutput() ? ",out," : ",in,") + freq;
            if (!AT.isEmpty() && !SELECTED.contains(key)) return null;
            if (!linked(tunnel, g, freq)) return null;
        }
        return AT.isEmpty() || SELECTED.contains(key) ? key : null;
    }

    /** Called only at the new-job site, after all busy/link checks. Unknown cases keep the old path. */
    public static boolean skip(int slot, IGrid g, ICraftingGrid c, BaseActionSource s, IAEItemStack request) {
        if (!ENABLED || s == null || s.getClass() != MachineSource.class || c == null || request == null ||
                !"appeng.me.cache.CraftingGridCache".equals(c.getClass().getName())) return false;
        try {
            String pos = location((MachineSource)s, g);
            if (pos == null || request.getStackSize() <= 0) return false;
            // This overload in 695 is an exact-key lookup when the pattern argument is null.
            boolean pattern = !c.getCraftingFor(request, null, -1, null).isEmpty();
            boolean emitter = c.canEmitFor(request);
            boolean skip = APPLY && !pattern && !emitter;
            if (!APPLY || (skip && SKIPS.add(pos))) {
                System.out.println("[AE2-284-IF] action=" + (skip ? "skip" : "check") + " at=" + pos
                    + " slot=" + slot + " damage=" + request.getItemDamage() + " tagged=" + request.hasTagCompound()
                    + " count=" + request.getStackSize() + " pattern=" + pattern + " emitter=" + emitter);
            }
            return skip;
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    static boolean fill(IMEMonitor<IAEItemStack> target, MachineSource source, IItemList<IAEItemStack> out) {
        if (!ENABLED || APPLY) return false;
        final String pos;
        try {
            pos = location(source, ((NetworkMonitor<?>)target).getGrid());
        } catch (RuntimeException disconnected) {
            return false;
        }
        if (pos == null) return false;
        long start = System.nanoTime();
        int seen = 0, mismatch = 0;
        for (IAEItemStack item : target.getStorageList()) {
            ++seen;
            long count = Math.max(0L, item.getStackSize());
            IAEItemStack actual = target.extractItems(item, Actionable.SIMULATE, source);
            if (actual == null ? count != 0 : count != actual.getStackSize() || !actual.equals(item)) ++mismatch;
            out.add(actual);
        }
        System.out.println("[AE2-284-IF] action=verify at=" + pos + " entries=" + seen
                + " mismatch=" + mismatch + " snapshot_us=" + (System.nanoTime()-start)/1000L);
        return true;
    }

    // Only the second inventory of a fresh CraftingContext supplies 'first'. Its target identity
    // has been verified inside the generated constructor. Nothing survives the current request.
    public static boolean pair(IMEMonitor<IAEItemStack> target, BaseActionSource source,
                               IItemList<IAEItemStack> out, MECraftingInventory first) {
        if ((!PAIR && !FLUID_PAIR) || source == null || source.getClass() != MachineSource.class ||
                target == null || target.getClass() != NetworkMonitor.class) return false;
        final String pos;
        IActionHost host = ((MachineSource)source).via;
        boolean fluid = FLUID_PAIR && host != null && "com.glodblock.github.common.parts.PartFluidExportBus"
                .equals(host.getClass().getName());
        try {
            IGrid g = ((NetworkMonitor<?>)target).getGrid();
            if (fluid) {
                if (g == null || !live(host.getActionableNode(), g)) return false;
                pos = "fluid";
            } else {
                if (!PAIR) return false;
                pos = location((MachineSource)source, g);
            }
        } catch (RuntimeException disconnected) {
            return false;
        }
        if (pos == null) return false;
        // The first model already simulated every item. Never use visible counts here.
        for (IAEItemStack item : first.getItemList()) out.add(item.copy());
        if (fluid) {
            if (FLUID_LOG.compareAndSet(false, true))
                System.out.println("[AE2-284-IO] fluidBus=pair source=PartFluidExportBus");
        } else if (PAIRS.add(pos)) System.out.println("[AE2-284-IF] action=pair at=" + pos);
        return true;
    }
}
