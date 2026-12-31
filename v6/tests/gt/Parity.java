import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.util.*;
import java.util.jar.*;
import java.lang.reflect.*;
import net.minecraftforge.common.util.ForgeDirection;

public class Parity extends ClassLoader implements Opcodes{
    public interface Input {boolean justUpdated();}
    public static class Stub {
        public ArrayList<Input> mDualInputHatches=new ArrayList<>(),mSmartInputHatches=new ArrayList<>();
        public long mTotalRunTime,mLastWorkingTick;
        public boolean batch;
        public int randomTickOffset,stop,seen;
        public byte[] mSidedRedstone=new byte[6];
        public byte validCoversMask;
        public boolean isBatchModeEnabled(){return batch;}
        public boolean tickCoverAtSide(ForgeDirection d){
            validCoversMask=0;
            seen=seen*10+d.ordinal()+1;
            return stop!=d.ordinal();
        }
    }
    // Keep the real control flow and verifier frames. Substitute only external dependencies.
    Class<?> slice(String path,String name,String... methods)throws Exception{
        var c=new ClassNode();
        try(var j=new JarFile(path)){
            new ClassReader(j.getInputStream(j.getJarEntry("gregtech/api/metatileentity/"+name+".class"))).accept(c,ClassReader.SKIP_DEBUG);
        }
        var w=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        var parent=org.objectweb.asm.Type.getInternalName(Stub.class);
        w.visit(c.version,ACC_PUBLIC,c.name,null,parent,null);
        var ctor=w.visitMethod(ACC_PUBLIC,"<init>","()V",null,null);
        ctor.visitCode();ctor.visitVarInsn(ALOAD,0);
        ctor.visitMethodInsn(INVOKESPECIAL,parent,"<init>","()V",false);
        ctor.visitInsn(RETURN);ctor.visitMaxs(1,1);ctor.visitEnd();
        for(var m:c.methods)if(Arrays.asList(methods).contains(m.name)){
            m.access=ACC_PUBLIC;
            for(var n:m.instructions){
                if(n instanceof TypeInsnNode t&&t.desc.endsWith("InputHatch"))t.desc="Parity$Input";
                if(n instanceof MethodInsnNode f){
                    if(f.name.equals("justUpdated"))f.owner="Parity$Input";
                    if(f.name.equals("tickCoverAtSide")||f.name.equals("isBatchModeEnabled"))f.owner=parent;
                }
            }
            m.accept(w);
        }
        w.visitEnd();
        var b=w.toByteArray();
        return defineClass(null,b,0,b.length);
    }
    static void run(String path)throws Exception{
        var loader=new Parity();
        var c=loader.slice(path,"CoverableTileEntity","doCoverThings","getSidedRedstoneMask");
        var a=(Stub)c.getConstructor().newInstance();
        var red=c.getMethod("getSidedRedstoneMask");
        var tick=c.getMethod("doCoverThings");
        for(int mask=0;mask<256;mask++){
            for(int i=0;i<6;i++){
                Arrays.fill(a.mSidedRedstone,(byte)0);
                a.mSidedRedstone[i]=(byte)mask;
                if((byte)red.invoke(a)!=((byte)mask>0?1<<i:0))throw new AssertionError();
            }
            for(int stop=0;stop<=6;stop++){
                a.seen=0;a.stop=stop;a.validCoversMask=(byte)mask;
                int seq=0;
                for(int i=0;i<6&&(i<=stop||(mask&(1<<stop))==0);i++)if((mask&(1<<i))!=0)seq=seq*10+i+1;
                if((boolean)tick.invoke(a)!=(stop==6||(mask&(1<<stop))==0)||a.seen!=seq)throw new AssertionError(mask+" "+stop+" "+a.seen+" "+seq);
            }
        }
        var b=loader.slice(path,"implementations/MTEMultiBlockBase","shouldCheckRecipeThisTick");
        var x=(Stub)b.getConstructor().newInstance();
        var check=b.getMethod("shouldCheckRecipeThisTick",long.class);
        x.randomTickOffset=17;
        for(int k=0;k<18;k++){
            x.mDualInputHatches.clear();x.mSmartInputHatches.clear();
            int d=k%3,s=k/3%3;
            x.batch=k>=9;
            if(d!=0){x.mDualInputHatches.add(()->{x.seen++;return d==2;});x.mDualInputHatches.add(()->{x.seen++;return false;});}
            if(s!=0)x.mSmartInputHatches.add(()->{x.seen+=10;return s==2;});
            for(int t=0;t<350;t++){
                x.mTotalRunTime=t;x.seen=0;
                boolean expected=d==2||s==2||(t>=100?(t+17)%100==0:!x.batch&&List.of(5,12,20,30,40,55,70,85).contains(t));
                if((boolean)check.invoke(x,(long)t)!=expected||x.seen!=((d==0?0:2)+(d!=2&&s!=0?10:0)))throw new AssertionError();
            }
        }
        System.out.println("PASS redstone, cover order, early exit, recipe timing and wakeup "+path);
    }
    public static void main(String[]args)throws Exception{for(String arg:args)run(arg);}
}
