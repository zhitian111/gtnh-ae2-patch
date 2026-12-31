import java.lang.reflect.*;
import net.minecraft.item.ItemStack;
import gregtech.common.tileentities.machines.MTEHatchInputBusME;
import appeng.util.item.AEItemStack;
public class Auto extends Check {
    static void publish(MTEHatchInputBusME b,String key,int n) throws Exception {
        var list=b.proxy.entries;
        list.clear();
        if(key!=null)list.add(AEItemStack.create(new ItemStack(key,n)));
        var method=MTEHatchInputBusME.class.getDeclaredMethod("refreshItemList");
        method.setAccessible(true);method.invoke(b);
    }
    public static void main(String[] args)throws Exception {
        boolean opt=args[0].equals("optimized");
        var b=bus(); b.autoPullItemList=true;
        publish(b,"dust",64);cycle(b);
        b.proxy.stock.put("foil",17L);publish(b,"foil",17);
        b.startRecipeProcessing();
        var fresh=b.func_70301_a(0);require(fresh.key.equals("foil")&&fresh.field_77994_a==17);
        fresh.field_77994_a-=5;Rules.end(b,true);
        require(b.proxy.stock.get("dust")==64&&b.proxy.stock.get("foil")==12L);
        require(b.proxy.modulate==2&&b.proxy.energy==9);
        publish(b,null,0);b.startRecipeProcessing();require(b.func_70301_a(0)==null);
        Rules.end(b,true);require(b.mInventory[16]==null);
        System.out.println("auto list: dust -> foil -> empty, simulations="+b.proxy.simulate+" real="+b.proxy.modulate);
        require(b.proxy.simulate==(opt?2:4));
        b.expediteRecipeCheck=true;
        publish(b,"foil",12);b.startRecipeProcessing();require(b.mInventory[16].field_77994_a==12);
        b.func_70301_a(0);Rules.end(b,true);require(b.proxy.simulate==(opt?4:6));
        b.expediteRecipeCheck=false;
        publish(b,"dust",64);b.startRecipeProcessing();publish(b,"foil",12);
        require(b.func_70301_a(0).key.equals("foil"));Rules.end(b,true);
        require(b.proxy.modulate==2);
    }
}
