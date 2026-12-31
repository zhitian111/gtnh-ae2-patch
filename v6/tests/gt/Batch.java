import net.minecraft.item.ItemStack;
import gregtech.common.tileentities.machines.MTEHatchInputBusME;
import java.util.Random;

/** Deterministic mixed checks. The observed trace is aggregated, not a transaction replay. */
public class Batch extends Check {
    public static void main(String[] args){
        Random rnd=new Random(182);
        long checks=0,reads=0,real=0,energy=0,sims=0;
        boolean opt=args.length>0&&args[0].equals("optimized");
        for(int trial=0;trial<500;trial++){
            var b=new MTEHatchInputBusME();
            b.autoPullItemList=rnd.nextBoolean();
            b.expediteRecipeCheck=trial%7==0;
            for(int i=0;i<16;i++){b.mInventory[i]=new ItemStack("k"+i,1);b.proxy.stock.put("k"+i,(long)rnd.nextInt(256));}
            for(int step=0;step<20;step++){
                checks++;
                int mask=rnd.nextInt(65536);
                long debit=0,modulates=0;
                b.startRecipeProcessing();
                for(int i=0;i<16;i++){
                    String key="k"+i;
                    long known=b.proxy.stock.get(key);
                    if((mask & (1<<i))==0)continue;
                    reads++;
                    if(rnd.nextInt(5)==0){known=rnd.nextInt(50);b.proxy.stock.put(key,known);}
                    var input=b.func_70301_a(i);
                    require((input==null?0:input.field_77994_a)==known);
                    int use=rnd.nextInt((int)known+1);
                    if(use!=0){debit+=use;modulates++;input.field_77994_a-=use;}
                }
                long before=b.proxy.simulate;
                Rules.end(b,true);
                int count=Integer.bitCount(mask);
                require(b.proxy.simulate-before==(opt&&!b.expediteRecipeCheck?16-count:0));
                energy+=debit;real+=modulates;
                for(int i=0;i<16;i++){
                    var info=b.mInventory[16+i];
                    require((info==null?0:info.field_77994_a)==b.proxy.stock.get("k"+i));
                }
            }
            sims+=b.proxy.simulate;
            real-=b.proxy.modulate;energy-=b.proxy.energy;
            require(real==0&&energy==0);
        }
        System.out.println("checks="+checks+" reads="+reads+" simulations="+sims+" debit and power mismatch="+real+","+energy);
    }
}
