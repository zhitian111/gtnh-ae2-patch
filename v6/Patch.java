import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;

public class Patch implements Opcodes {
    static final String FOCUS="appeng/me/storage/Focus";
    static final String LIST="Lappeng/api/storage/data/IItemList;";
    static final String GT="gregtech/api/metatileentity/";
    static ClassNode read(byte[] data) {
        var c=new ClassNode();
        new ClassReader(data).accept(c,0);
        return c;
    }
    static MethodNode method(ClassNode c,String name){
        var list=c.methods.stream().filter(m->m.name.equals(name)).toList();
        if(list.size()!=1)throw new IllegalStateException(name);
        return list.getFirst();
    }
    static MethodInsnNode call(MethodNode m, String name) {
        List<MethodInsnNode> found=new ArrayList<>();
        for(var ins:m.instructions)if(ins instanceof MethodInsnNode i && i.name.equals(name))found.add(i);
        if(found.size()!=1)throw new IllegalStateException(m.name+"."+name);
        return found.getFirst();
    }
    static void monitor(ClassNode c) {
        var m=method(c,"postChange");
        var i=call(m,"getAvailableItem");
        m.instructions.set(i,new MethodInsnNode(INVOKESTATIC,FOCUS,"query","(L"+i.owner+";"+i.desc.substring(1),false));

        // Invalidate the cache even on a quiet grid. Only skip the listener walk.
        m=method(c,"notifyListenersOfChange");
        var site=call(m,"getListeners").getPrevious();
        while(site.getPrevious().getOpcode()<0)site=site.getPrevious();
        if(!(site.getPrevious() instanceof FieldInsnNode f) ||
                !f.name.equals("hasChanged") || f.getOpcode()!=PUTFIELD) throw new AssertionError();
        var p=new MethodNode();
        Label resume=new Label();
        p.visitVarInsn(ALOAD,0);
        p.visitFieldInsn(GETFIELD,c.name,"listeners","Ljava/util/Map;");
        p.visitMethodInsn(INVOKEINTERFACE,"java/util/Map","isEmpty","()Z",true);
        p.visitJumpInsn(IFEQ,resume);
        p.visitInsn(RETURN);
        p.visitLabel(resume);
        p.visitFrame(F_SAME,0,null,0,null);
        m.instructions.insertBefore(site,p.instructions);
    }
    static void network(ClassNode c) {
        var m=method(c,"getAvailableItems");
        var i=call(m,"iterator");
        if(!(i.getPrevious() instanceof VarInsnNode v) || v.var!=13)throw new AssertionError();
        m.instructions.insertBefore(i,new VarInsnNode(ALOAD,12));
        m.instructions.insertBefore(i,new VarInsnNode(ILOAD,2));
        m.instructions.set(i,new MethodInsnNode(INVOKESTATIC,FOCUS,"entries","("+LIST+LIST+"I)Ljava/util/Iterator;",false));
    }
    static void idle(ClassNode c){
        var m=method(c,"shouldCheckRecipeThisTick");
        int count=0;
        for(var n:m.instructions.toArray()){
            if(!(n instanceof FieldInsnNode field) || !Set.of("mDualInputHatches","mSmartInputHatches").contains(field.name))continue;
            var start=n.getPrevious();
            if(start.getOpcode()!=ALOAD)throw new AssertionError();
            var end=n.getNext();
            while(end.getOpcode()!=IFEQ)end=end.getNext();
            // Go directly to the original end-of-iteration test for an empty list.
            var pre=new InsnList();
            pre.add(new VarInsnNode(ALOAD,0));
            pre.add(field.clone(null));
            pre.add(new MethodInsnNode(INVOKEVIRTUAL,"java/util/ArrayList","isEmpty","()Z",false));
            pre.add(new JumpInsnNode(IFNE,((JumpInsnNode)end).label));
            m.instructions.insertBefore(start,pre);
            count++;
        }
        if(count!=2)throw new AssertionError();
    }
    static void reset(MethodNode m){
        m.instructions.clear();
        m.localVariables=null;
        if(!m.tryCatchBlocks.isEmpty())throw new AssertionError();
    }
    static void covers(ClassNode c){
        var m=method(c,"getSidedRedstoneMask");
        reset(m);
        m.visitInsn(ICONST_0);
        for(int i=0;i<6;i++){
            m.visitVarInsn(ALOAD,0);
            m.visitFieldInsn(GETFIELD,c.name,"mSidedRedstone","[B");
            m.visitInsn(ICONST_0+i);
            m.visitInsn(BALOAD);
            // -signedByte has its sign bit set exactly for positive signals.
            m.visitInsn(INEG);
            m.visitIntInsn(BIPUSH,31);
            m.visitInsn(IUSHR);
            m.visitInsn(ICONST_0+i);
            m.visitInsn(ISHL);
            m.visitInsn(IOR);
        }
        m.visitInsn(IRETURN);
        var v=method(c,"doCoverThings");
        var tick=call(v,"tickCoverAtSide");
        reset(v);
        var loop=new Label();
        var done=new Label();
        v.visitVarInsn(ALOAD,0);
        v.visitFieldInsn(GETFIELD,c.name,"validCoversMask","B");
        v.visitIntInsn(BIPUSH,63);
        v.visitInsn(IAND);
        v.visitVarInsn(ISTORE,1);
        v.visitLabel(loop);
        v.visitFrame(F_APPEND,1,new Object[]{INTEGER},0,null);
        v.visitVarInsn(ILOAD,1);
        v.visitJumpInsn(IFEQ,done);
        v.visitVarInsn(ALOAD,0);
        v.visitFieldInsn(GETSTATIC,"net/minecraftforge/common/util/ForgeDirection","VALID_DIRECTIONS","[Lnet/minecraftforge/common/util/ForgeDirection;");
        v.visitVarInsn(ILOAD,1);
        v.visitMethodInsn(INVOKESTATIC,"java/lang/Integer","numberOfTrailingZeros","(I)I",false);
        v.visitInsn(AALOAD);
        tick.accept(v);
        v.visitVarInsn(ILOAD,1);
        v.visitVarInsn(ILOAD,1);
        v.visitInsn(ICONST_1);
        v.visitInsn(ISUB);
        v.visitInsn(IAND);
        v.visitVarInsn(ISTORE,1);
        v.visitJumpInsn(IFNE,loop);
        v.visitInsn(ICONST_0);
        v.visitInsn(IRETURN);
        v.visitLabel(done);
        v.visitFrame(F_SAME,0,null,0,null);
        v.visitInsn(ICONST_1);
        v.visitInsn(IRETURN);
    }
    static void fluid(ClassNode c){
        var m=method(c,"usePlan");
        int count=0;
        for(var n:m.instructions.toArray()){
            if(!(n instanceof MethodInsnNode f)||!f.name.equals("getFluidGrid"))continue;
            if(++count==1){
                if(!(n.getNext() instanceof VarInsnNode v)||v.var!=4||v.getOpcode()!=ASTORE)throw new AssertionError();
            }else if(count==2){
                if(n.getPrevious().getOpcode()!=ALOAD||!(n.getNext() instanceof MethodInsnNode next)||!next.name.equals("requireNonNull"))throw new AssertionError();
                m.instructions.set(n.getPrevious(),new VarInsnNode(ALOAD,4));
                m.instructions.remove(n);
            }
        }
        if(count!=2)throw new AssertionError();
    }
    static void export(byte[] before,String dir,java.util.function.Consumer<ClassNode> modify)throws Exception{
        var c=read(before);
        modify.accept(c);
        var w=new ClassWriter(new ClassReader(before),ClassWriter.COMPUTE_MAXS);
        c.accept(w);
        byte[] bytes=w.toByteArray();
        var after=read(bytes);
        for(MethodNode m:after.methods)new Analyzer<>(new BasicVerifier()).analyze(after.name,m);
        var path=Path.of(dir,after.name+".class");
        Files.createDirectories(path.getParent());
        Files.write(path,bytes);
        System.out.println("PASS ASM "+after.name+" methods="+after.methods.size());
    }
    static byte[] src(JarFile j,String name)throws Exception{
        try(var in=j.getInputStream(j.getJarEntry(name+".class"))){return in.readAllBytes();}
    }
    public static void main(String[] args)throws Exception{
        try(var jar=new JarFile(args[1])){
            if(args[0].equals("gt")){
                export(Deferred.patch(src(jar,Deferred.BUS)),args[2],c->{});
                export(src(jar,GT+"CoverableTileEntity"),args[2],Patch::covers);
                export(src(jar,GT+"implementations/MTEMultiBlockBase"),args[2],Patch::idle);
            }else if(args[0].equals("fc")){
                export(src(jar,"com/glodblock/github/util/DualityFluidInterface"),args[2],Patch::fluid);
            }else if(args[0].equals("ae")){
                export(src(jar,"appeng/me/storage/NetworkInventoryHandler"),args[2],Patch::network);
                export(src(jar,"appeng/me/cache/NetworkMonitor"),args[2],Patch::monitor);
            }
        }
    }
}
