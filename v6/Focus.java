package appeng.me.storage;

import java.util.Collections;
import java.util.Iterator;
import appeng.api.storage.IMEInventoryHandler;
import appeng.api.storage.data.*;
import appeng.util.item.HashBasedItemList;
import appeng.util.item.FluidList;

/** An interest notification asks for one key. Keep the original graph traversal and filters.
 * No inventory results are cached. Nested calls must carry this exact iteration ID.
 */
@SuppressWarnings({"rawtypes", "unchecked"})
public final class Focus {
    private static final ThreadLocal<Focus> current = new ThreadLocal<>();
    private static final boolean off = Boolean.getBoolean("gtnh.v6.disableFocus");
    private final IAEStack key;
    private final int pass;

    private Focus(IAEStack key, int pass) { this.key = key; this.pass = pass; }

    public static IAEStack query(IMEInventoryHandler h, IAEStack key, int pass) {
        if (off || key == null || !(h instanceof NetworkInventoryHandler))
            return h.getAvailableItem(key, pass);
        Focus outer = current.get();
        current.set(new Focus(key, pass));
        try {
            return h.getAvailableItem(key, pass);
        } finally {
            if (outer == null) current.remove();
            else current.set(outer);
        }
    }

    public static Iterator entries(IItemList result, IItemList scratch, int pass) {
        if (off || result != scratch) return result.iterator();
        Focus f = current.get();
        if (f == null || f.pass != pass ||
            !((result instanceof HashBasedItemList && f.key instanceof IAEItemStack)
             || (result instanceof FluidList && f.key instanceof IAEFluidStack)))
            return result.iterator();
        IAEStack match = result.findPrecise(f.key);
        return match != null && match.isMeaningful()
            ? Collections.singleton(match).iterator() : Collections.emptyIterator();
    }
}
