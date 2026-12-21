def extend(types):
    types.update({
        'net.minecraft.item.ItemStack':'class ItemStack {}',
        'net.minecraft.world.World':'class World {}',
        'net.minecraft.nbt.NBTBase':'class NBTBase {}', 'net.minecraft.nbt.NBTTagCompound':'class NBTTagCompound extends NBTBase {}',
        'appeng.api.util.DimensionalCoord':'''class DimensionalCoord {
            public int dim,x,y,z;
            public DimensionalCoord(int d,int a,int b,int c){dim=d;x=a;y=b;z=c;}
            public int getDimension(){return dim;}
        }''',
         'appeng.api.networking.IGridCache':'interface IGridCache {}',
        'appeng.api.networking.IGrid':'''interface IGrid {
            default <T extends IGridCache> T getCache(Class<T> type){throw new UnsupportedOperationException();}
        }''',
        'appeng.api.networking.storage.IStorageGrid':'interface IStorageGrid extends IGridCache {appeng.api.storage.IMEMonitor<IAEItemStack> getItemInventory();}',
        'appeng.api.networking.IGridBlock':'interface IGridBlock {appeng.api.util.DimensionalCoord getLocation();}',
        'appeng.api.networking.IGridNode':'''interface IGridNode {
            IGrid getGrid();
            default boolean isActive(){return true;}
            default IGridBlock getGridBlock(){return ()->new appeng.api.util.DimensionalCoord(0,100,64,200);}
        }''',
        'appeng.api.networking.crafting.ICraftingRequester':'interface ICraftingRequester {}',
        'appeng.api.networking.crafting.ICraftingJob':'interface ICraftingJob {}',
        'appeng.api.networking.crafting.ICraftingLink':'''interface ICraftingLink {
            default boolean isDone(){return false;}
            default boolean isCanceled(){return false;}
        }''',
        'appeng.tile.misc.TileInterface':'''class TileInterface implements IActionHost,appeng.api.networking.crafting.ICraftingRequester {
            private final IGridNode node;
            public TileInterface(IGridNode n){node=n;}
            public IGridNode getActionableNode(){return node;}
        }''',
        'appeng.util.InventoryAdaptor':'''class InventoryAdaptor {
            public boolean full;
            public net.minecraft.item.ItemStack simulateAdd(net.minecraft.item.ItemStack i){return full?i:null;}
        }''',
        'appeng.api.networking.crafting.ICraftingGrid':'''interface ICraftingGrid extends IGridCache {
            default ImmutableMap<IAEItemStack,ImmutableList<ICraftingPatternDetails>> getCraftingPatterns(){return ImmutableMap.of();}
            ImmutableCollection<ICraftingPatternDetails> getCraftingFor(IAEItemStack i, ICraftingPatternDetails p, int n, World w);
            boolean canEmitFor(IAEItemStack i);
            Future<ICraftingJob> beginCraftingJob(World w,IGrid g,BaseActionSource s,IAEItemStack i,ICraftingCallback c);
            ICraftingLink submitJob(ICraftingJob j,ICraftingRequester r,ICraftingCPU c,boolean a,BaseActionSource s);
        }''',
        'appeng.me.cache.CraftingGridCache':'''class CraftingGridCache implements ICraftingGrid {
            public int starts,submits,queries;
            public long last;
            public boolean emit,pattern,broken;
            public CompletableFuture<ICraftingJob> future;
            public ImmutableCollection<ICraftingPatternDetails> getCraftingFor(IAEItemStack i,ICraftingPatternDetails p,int n,World w) {
                if(p!=null||!i.hasTagCompound())throw new AssertionError("exact stack required");
                queries++;
                if(broken)throw new IllegalStateException();
                return pattern?ImmutableList.of(new ICraftingPatternDetails(){}):ImmutableList.of();
            }
            public boolean canEmitFor(IAEItemStack i){return emit;}
            public Future<ICraftingJob> beginCraftingJob(World w,IGrid g,BaseActionSource s,IAEItemStack i,ICraftingCallback c){
                starts++; last=i.getStackSize(); future=new CompletableFuture<>();return future;
            }
            public void finish(){future.complete(new ICraftingJob(){});}
            public ICraftingLink submitJob(ICraftingJob j,ICraftingRequester r,ICraftingCPU c,boolean a,BaseActionSource s){
                submits++;return new ICraftingLink(){};
            }
        }''',
        'appeng.api.networking.crafting.ICraftingPatternDetails':'interface ICraftingPatternDetails {}',
    })
    k='appeng.api.storage.data.IAEItemStack'
    types[k]=types[k].replace('IAEItemStack copy();','''IAEItemStack copy();
        default net.minecraft.item.ItemStack getItemStack(){return new net.minecraft.item.ItemStack();}
        default boolean hasTagCompound(){return true;}
        default int getItemDamage(){return 2;}''')
    k='appeng.api.storage.data.IAEStack'
    types[k]=types[k].replace('long getStackSize();','long getStackSize(); default T setStackSize(long v){decStackSize(getStackSize()-v);return (T)this;}')
    types.update({
        'net.minecraft.inventory.Container':'class Container {}',
        'net.minecraft.inventory.IInventory':'interface IInventory {}',
        'net.minecraft.inventory.InventoryCrafting':'class InventoryCrafting implements IInventory {}',
        'net.minecraft.item.Item':'class Item {}',
        'net.minecraft.world.WorldServer':'class WorldServer extends World {}',
    })
    types.update({
        'appeng.parts.AEBasePart':'''abstract class AEBasePart implements IActionHost,ICraftingRequester {
            public IGridNode node;
            public net.minecraftforge.common.util.ForgeDirection side;
            public AEBasePart(IGridNode n, net.minecraftforge.common.util.ForgeDirection s){node=n;side=s;}
            public IGridNode getActionableNode(){return node;}
            public net.minecraftforge.common.util.ForgeDirection getSide(){return side;}
        }''',
        'appeng.parts.misc.PartInterface':'''class PartInterface extends appeng.parts.AEBasePart {
            public PartInterface(IGridNode n, net.minecraftforge.common.util.ForgeDirection s){super(n,s);}
        }''',
        'com.glodblock.github.common.tile.TileFluidInterface':'''class TileFluidInterface extends appeng.tile.misc.TileInterface {
            public TileFluidInterface(IGridNode n){super(n);}
        }''',
        'com.glodblock.github.common.parts.PartFluidInterface':'''class PartFluidInterface extends appeng.parts.misc.PartInterface {
            public PartFluidInterface(IGridNode n, net.minecraftforge.common.util.ForgeDirection s){super(n,s);}
        }''',
        'appeng.parts.p2p.PartP2PTunnel':'''abstract class PartP2PTunnel<T extends PartP2PTunnel> extends appeng.parts.AEBasePart {
            public boolean output, broken;
            public long freq;
            public T input;
            public java.util.List<T> outputs=new java.util.ArrayList<>();
            public PartP2PTunnel(IGridNode n, net.minecraftforge.common.util.ForgeDirection s){super(n,s);}
            public T getInput(){return input;}
            public boolean isOutput(){return output;}
            public long getFrequency(){return freq;}
            public appeng.me.cache.helpers.TunnelCollection<T> getOutputs() throws appeng.me.GridAccessException{
                if(broken)throw new appeng.me.GridAccessException();
                return new appeng.me.cache.helpers.TunnelCollection<>(outputs,getClass());
            }
        }''',
        'com.glodblock.github.common.parts.PartFluidP2PInterface':'''class PartFluidP2PInterface extends appeng.parts.p2p.PartP2PTunnel<PartFluidP2PInterface> {
            public PartFluidP2PInterface(IGridNode n, net.minecraftforge.common.util.ForgeDirection s){super(n,s);}
        }''',
    })
