import gregtech.common.tileentities.machines.MTEHatchInputBusME;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import net.minecraft.item.ItemStack;
import java.nio.file.*;
public class Check {
    static MTEHatchInputBusME bus(){
        MTEHatchInputBusME b=new MTEHatchInputBusME();
        b.mInventory[0]=new ItemStack("dust",1);b.proxy.stock.put("dust",64L);return b;
    }
    static void require(boolean b){if(!b)throw new AssertionError();}
    static void cycle(MTEHatchInputBusME b){
        b.startRecipeProcessing();
        var stack=b.func_70301_a(0);
        require(stack.field_77994_a==64);
        stack.field_77994_a-=4;
        require(b.endRecipeProcessing(new MTEMultiBlockBase()).ok());
        require(b.proxy.stock.get("dust")==60L);
        b.proxy.stock.put("dust",64L);
    }
    public static void main(String[] args)throws Exception {
        var b=bus();
        Thread.currentThread().setName("Server thread");
        cycle(b);
        System.out.println("SIMULATE="+b.proxy.simulate+" MODULATE="+b.proxy.modulate+" power="+b.proxy.energy);
        if(args[0].equals("target")) {
            Path dest=Path.of(args[1]);
            System.out.println("ready");System.out.flush();
            long end=System.nanoTime()+15_000_000_000L;
            while(!Files.exists(dest)&&System.nanoTime()<end){cycle(b);Thread.sleep(2);}
            cycle(b);require(Files.exists(dest));require(b.proxy.simulate==b.proxy.modulate*2);
        }else if(args[0].equals("one"))require(b.proxy.simulate==1&&b.proxy.modulate==1);
        else require(b.proxy.simulate==2&&b.proxy.modulate==1);
    }
}
