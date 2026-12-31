import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import java.util.HexFormat;
import java.security.MessageDigest;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Offline transformer, bound to the precise GT version of the test instance. */
public final class Deferred implements Opcodes {
    static final String BUS="gregtech/common/tileentities/machines/MTEHatchInputBusME";
    static final String KEY="mepulse$pending";
    static final String STACK="Lnet/minecraft/item/ItemStack;";
    static final String PROXY="appeng/me/helpers/AENetworkProxy";
    static MethodNode method(ClassNode c,String name){
        var found=c.methods.stream().filter(m->m.name.equals(name)).toList();
        if(found.size()!=1)throw new IllegalArgumentException(name);
        return found.get(0);
    }
    static void value(MethodVisitor v,String key,String desc){
        v.visitVarInsn(ALOAD,0);v.visitFieldInsn(GETFIELD,BUS,key,desc);
    }
    static void setMask(MethodVisitor v,int n){
        v.visitVarInsn(ALOAD,0);v.visitLdcInsn(n);v.visitFieldInsn(PUTFIELD,BUS,KEY,"I");
    }
    static void start(ClassNode c){
        var method=method(c,"startRecipeProcessing");
        var pre=new MethodNode();
        Label original=new Label();
        setMask(pre,0);
        pre.visitLdcInsn("gtnh.meinput.defer");
        pre.visitLdcInsn("true");
        pre.visitMethodInsn(INVOKESTATIC,"java/lang/System","getProperty","(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",false);
        pre.visitMethodInsn(INVOKESTATIC,"java/lang/Boolean","parseBoolean","(Ljava/lang/String;)Z",false);
        pre.visitJumpInsn(IFEQ,original);
        pre.visitVarInsn(ALOAD,0);
        pre.visitMethodInsn(INVOKEVIRTUAL,"java/lang/Object","getClass","()Ljava/lang/Class;",false);
        pre.visitLdcInsn(Type.getObjectType(BUS));
        pre.visitJumpInsn(IF_ACMPNE,original);
        for(String name:List.of("processingRecipe","expediteRecipeCheck")){
            value(pre,name,"Z");pre.visitJumpInsn(IFNE,original);
        }
        Label checkGrid=new Label();
        value(pre,"autoPullItemList","Z");
        pre.visitJumpInsn(IFEQ,checkGrid);
        pre.visitLdcInsn("gtnh.meinput.auto");
        pre.visitLdcInsn("true");
        pre.visitMethodInsn(INVOKESTATIC,"java/lang/System","getProperty","(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",false);
        pre.visitMethodInsn(INVOKESTATIC,"java/lang/Boolean","parseBoolean","(Ljava/lang/String;)Z",false);
        pre.visitJumpInsn(IFEQ,original);
        pre.visitLabel(checkGrid);pre.visitFrame(F_SAME,0,null,0,null);
        value(pre,"gridProxy","L"+PROXY+";");
        pre.visitJumpInsn(IFNULL,original);
        value(pre,"gridProxy","L"+PROXY+";");
        pre.visitMethodInsn(INVOKEVIRTUAL,PROXY,"isActive","()Z",false);
        pre.visitJumpInsn(IFEQ,original);
        pre.visitVarInsn(ALOAD,0);
        pre.visitMethodInsn(INVOKEVIRTUAL,BUS,"isAllowedToWork","()Z",false);
        pre.visitJumpInsn(IFEQ,original);
        pre.visitVarInsn(ALOAD,0);pre.visitInsn(ICONST_1);pre.visitFieldInsn(PUTFIELD,BUS,"processingRecipe","Z");
        setMask(pre,65535);
        pre.visitInsn(RETURN);
        pre.visitLabel(original);
        pre.visitFrame(F_SAME,0,null,0,null);
        method.instructions.insert(pre.instructions);
    }
    static void read(ClassNode c){
        // Record a completed simulation (including a normal miss). Never use a previous result.
        var m=method(c,"func_70301_a");
        int found=0;
        for(var insn:m.instructions.toArray()){
            if(insn instanceof MethodInsnNode i && i.owner.equals("appeng/api/storage/IMEMonitor") && i.name.equals("extractItems")){
                if(!(i.getNext() instanceof TypeInsnNode t) || t.getOpcode()!=CHECKCAST)throw new IllegalStateException();
                var a=new MethodNode();
                a.visitVarInsn(ALOAD,0);a.visitInsn(DUP);a.visitFieldInsn(GETFIELD,BUS,KEY,"I");
                a.visitInsn(ICONST_1);a.visitVarInsn(ILOAD,1);a.visitInsn(ISHL);
                a.visitInsn(ICONST_M1);a.visitInsn(IXOR);a.visitInsn(IAND);
                a.visitFieldInsn(PUTFIELD,BUS,KEY,"I");
                m.instructions.insert(t,a.instructions);found++;
            }
        }
        if(found!=1)throw new IllegalStateException();
    }
    static void finish(ClassNode c){
        // Preserve info for unvisited slots. The original debit, energy, and shutdown bytecode follows unchanged.
        var method=method(c,"endRecipeProcessing");
        MethodNode pre=new MethodNode();
        pre.visitVarInsn(ALOAD,0);
        pre.visitMethodInsn(INVOKESPECIAL,BUS,"mepulse$finish","()V",false);
        method.instructions.insert(pre.instructions);
        MethodNode v=new MethodNode(ACC_PRIVATE,"mepulse$finish","()V",null,null);
        Label done=new Label();
        value(v,KEY,"I");v.visitJumpInsn(IFEQ,done);
        value(v,KEY,"I");v.visitVarInsn(ISTORE,1);
        setMask(v,0);
        v.visitInsn(ICONST_0);v.visitVarInsn(ISTORE,2);
        Label loop=new Label(),next=new Label();
        v.visitLabel(loop);v.visitFrame(F_APPEND,2,new Object[]{INTEGER,INTEGER},0,null);
        v.visitVarInsn(ILOAD,1);v.visitInsn(ICONST_1);v.visitVarInsn(ILOAD,2);v.visitInsn(ISHL);
        v.visitInsn(IAND);v.visitJumpInsn(IFEQ,next);
        v.visitVarInsn(ALOAD,0);v.visitVarInsn(ILOAD,2);value(v,"mInventory","["+STACK);
        v.visitVarInsn(ILOAD,2);v.visitInsn(AALOAD);
        v.visitMethodInsn(INVOKEVIRTUAL,BUS,"updateInformationSlot","(I"+STACK+")"+STACK,false);v.visitInsn(POP);
        v.visitLabel(next);v.visitFrame(F_SAME,0,null,0,null);
        v.visitIincInsn(2,1);v.visitVarInsn(ILOAD,2);v.visitIntInsn(BIPUSH,16);v.visitJumpInsn(IF_ICMPLT,loop);
        v.visitLabel(done);v.visitFrame(F_CHOP,2,null,0,null);v.visitInsn(RETURN);
        c.methods.add(v);
    }
    static byte[] patch(byte[] bytes){
        var c=new ClassNode();var reader=new ClassReader(bytes);reader.accept(c,0);
        if(!BUS.equals(c.name)||c.fields.stream().anyMatch(f->f.name.equals(KEY)))throw new IllegalArgumentException();
        c.fields.add(new FieldNode(ACC_PRIVATE|ACC_TRANSIENT,KEY,"I",null,null));
        start(c);read(c);finish(c);
        var w=new ClassWriter(reader,ClassWriter.COMPUTE_MAXS);c.accept(w);return w.toByteArray();
    }
    public static void main(String[] args)throws Exception{
        Path file=Path.of(args[0]);
        if(!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)))
                .equals("4ab7ce174a8f6fb7a90d8d11d56056aab2de577c36c6084b37ce890d7b1d67bf"))throw new IllegalArgumentException("GT version mismatch");
        try(var jar=new JarFile(file.toFile())){
            Files.write(Path.of(args[1]),patch(jar.getInputStream(jar.getJarEntry(BUS+".class")).readAllBytes()));
        }
    }
}
