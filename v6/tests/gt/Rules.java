import gregtech.common.tileentities.machines.MTEHatchInputBusME;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import net.minecraft.item.ItemStack;
import java.util.*;
public class Rules extends Check {
    static class OtherBus extends MTEHatchInputBusME {}
    static boolean optimized;
    static void end(MTEHatchInputBusME b,boolean good){
        var c=new MTEMultiBlockBase();
        require(b.endRecipeProcessing(c).ok()==good && c.stopped!=good && !b.processingRecipe);
        for(int i=0;i<16;i++)require(b.savedStackSizes[i]==0 && b.shadowInventory[i]==null);
    }
    static void start(MTEHatchInputBusME b) { b.startRecipeProcessing(); require(b.processingRecipe); }
    static void flags(){
        for(int k=0;k<6;k++) {
            if(k==1&&optimized&&Boolean.parseBoolean(System.getProperty("gtnh.meinput.auto","true"))) continue;
            MTEHatchInputBusME b=k==5?new OtherBus():bus();
            b.mInventory[0]=new ItemStack("dust",1);
            b.proxy.stock.put("dust",64L);
            if(k==0)b.expediteRecipeCheck=true;
            if(k==1)b.autoPullItemList=true;
            if(k==2)b.proxy.active=false;
            if(k==3)b.allowed=false;
            if(k==4)b.processingRecipe=true;
            start(b);
            if(k==2||k==3)require(b.func_70301_a(0)==null && b.proxy.simulate==0);
            else {
                require(b.proxy.simulate==1&&b.mInventory[16].field_77994_a==64);
                require(b.func_70301_a(0).field_77994_a==64&&b.proxy.simulate==2);
                if(k==0)require(b.justHadNewItems);
            }
            end(b,true);require(b.proxy.modulate==0);
        }
    }
    static void changes(){
        var b=bus();start(b);b.proxy.stock.put("dust",3L);
        require(b.func_70301_a(0).field_77994_a==3);
        b.proxy.stock.put("dust",6L);
        var now=b.func_70301_a(0);require(now.field_77994_a==6);
        now.field_77994_a-=2;end(b,true);
        require(b.proxy.energy==2&&b.proxy.modulate==1&&b.proxy.stock.get("dust")==4);
        require(b.proxy.simulate==(optimized?2:3));
        b.proxy.forbidden.add("dust");start(b);require(b.func_70301_a(0)==null);end(b,true);
        b.proxy.forbidden.clear();start(b);require(b.func_70301_a(0).field_77994_a==4);end(b,true);
        b.proxy.stock.clear();start(b);require(b.func_70301_a(0)==null);end(b,true);
        b.proxy.stock.put("dust",5_000_000_000L);start(b);
        require(b.func_70301_a(0).field_77994_a==Integer.MAX_VALUE);end(b,true);
        b.proxy.fail=true;start(b);require(b.func_70301_a(0)==null);end(b,true);
        b.proxy.fail=false;start(b);b.func_70301_a(0).field_77994_a-=1;b.proxy.reject=true;
        end(b,false);require(b.proxy.modulate==2 && b.proxy.stock.get("dust")==5_000_000_000L);
        var c=bus();start(c);c.func_70301_a(0).field_77994_a-=14;c.proxy.stock.put("dust",2L);
        end(c,false);require(c.proxy.modulate==1&&c.proxy.stock.get("dust")==0);
        c=bus();start(c);c.func_70301_a(0).field_77994_a--;c.proxy.fail=true;end(c,false);
        c=bus();start(c);c.proxy.active=false;require(c.func_70301_a(0)==null);end(c,true);
        require(c.proxy.modulate==0);
    }
    public static void main(String[]args) {
        optimized=args[0].equals("optimized");flags();changes();
        var b=bus();
        b.mInventory[3]=new ItemStack("dust:nbt2",1);
        b.mInventory[15]=new ItemStack("spare",1);
        b.proxy.stock.put("dust:nbt2",17L);b.proxy.stock.put("spare",33L);
        b.mInventory[32]=new ItemStack("circuit",1);b.mInventory[33]=new ItemStack("manual",1);
        start(b);require(b.func_70301_a(32)==b.mInventory[32]&&b.func_70301_a(33)==b.mInventory[33]);
        require(b.func_70301_a(16)==null);
        require(b.func_70301_a(3).field_77994_a==17);end(b,true);
        require(b.mInventory[16].field_77994_a==64&&b.mInventory[31].field_77994_a==33);
        require(b.proxy.simulate==(optimized?3:4));
        start(b);end(b,true);
        require(b.proxy.simulate==(optimized?6:7));
        System.out.println("Flags, repeated reads, changed stock, limits, rejects, missing, partial reads and debit tests passed");
    }
}
