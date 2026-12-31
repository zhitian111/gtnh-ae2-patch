import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import java.security.MessageDigest;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;

public class Upgrade implements Opcodes {
    static final String C="com/glodblock/github/client/gui/container/",
        ROOT=C+"base/FCContainerMonitor", ITEM=C+"ContainerItemMonitor",
        NORMAL=C+"ContainerFluidPatternTerminal", EX=NORMAL+"Ex",
        BUF="com/glodblock/github/network/SPacketMEUpdateBuffer",
        PINS="appeng/items/contents/PinsHandler", ARR="[Lappeng/api/storage/data/IAEItemStack;",
        PREFIX="gtnh284$", AFTER=PREFIX+"afterPins";
    static final List<String> methods=List.of("processItemList","postChange");

    static void require(boolean ok){if(!ok)throw new IllegalStateException();}
    static MethodNode only(ClassNode c,String name){
        var r=c.methods.stream().filter(m->m.name.equals(name)).toList();
        require(r.size()==1);return r.getFirst();
    }
    static ClassNode read(byte[] bytes){
        var c=new ClassNode();new ClassReader(bytes).accept(c,0);return c;
    }
    // Reuse the v5 gate once on the common item monitor. Its two former
    // subclasses inherit it, so player priority and tick rollover stay identical.
    static void promote(ClassNode item,ClassNode normal,ClassNode ex){
        for(var f:normal.fields)if(f.name.startsWith(PREFIX))item.fields.add(f);
        for(String name:methods){
            var orig=only(item,name);
            var gate=only(normal,name);
            require(orig.desc.equals(gate.desc));
            orig.name=PREFIX+name;
            orig.access=ACC_PRIVATE;
            int calls=0;
            for(var n:gate.instructions){
                if(n instanceof FieldInsnNode f && f.owner.equals(NORMAL))f.owner=ITEM;
                if(n instanceof MethodInsnNode m && m.name.equals(name)){
                    require(m.getOpcode()==INVOKESPECIAL && m.owner.equals(C+"base/FCContainerEncodeTerminal"));
                    m.owner=ITEM;m.name=orig.name;calls++;
                }
            }
            require(calls==1);item.methods.add(gate);
        }
        for(var c:List.of(normal,ex)){
            c.methods.removeIf(m->methods.contains(m.name));
            c.fields.removeIf(f->f.name.startsWith(PREFIX));
        }
    }
    static void buffer(ClassNode c){
        int count=0;
        for(var n:only(c,"scheduleItemUpdate").instructions){
            if(n instanceof TypeInsnNode t && t.getOpcode()==INSTANCEOF && t.desc.equals(NORMAL)){
                // This branch goes to the v5 newest-value handler. The following
                // Ex check remains false for every non-item window.
                t.desc=ITEM;count++;
            }
        }
        require(count==1);
    }
    static MethodNode hook(ClassNode c){
        var m=new MethodNode(ACC_PROTECTED,AFTER,"(Z)V",null,null);
        c.methods.add(m);return m;
    }
    static void sync(MethodVisitor m){
        m.visitVarInsn(ALOAD,0);
        m.visitMethodInsn(INVOKEVIRTUAL,ROOT,"onListUpdate","()V",false);
        m.visitInsn(RETURN);
    }
    static void pins(ClassNode root,ClassNode item){
        var update=only(root,"updatePins");
        int sites=0;
        for(var n:update.instructions.toArray()){
            if(n instanceof MethodInsnNode m && m.name.equals("onListUpdate")){
                require(m.owner.equals(ROOT) && m.desc.equals("()V"));
                update.instructions.insertBefore(n,new VarInsnNode(ILOAD,1));
                m.name=AFTER;m.desc="(Z)V";sites++;
            }
        }
        require(sites==1);
        sync(hook(root)); // fluids and essentia stay on the stock path
        var m=hook(item);
        String cache=PREFIX+"pinsSnapshot", age=PREFIX+"pinsAge";
        item.fields.add(new FieldNode(ACC_PRIVATE,cache,ARR,null,null));
        item.fields.add(new FieldNode(ACC_PRIVATE,age,"I",null,null));
        // AE2 695 update(force) has already run and replaces its cached array
        // whenever it publishes changed pins. Only suppress redundant full lists.
        var full=new Label();
        m.visitVarInsn(ALOAD,0);
        m.visitFieldInsn(GETFIELD,ROOT,"pinsHandler","L"+PINS+";");
        m.visitMethodInsn(INVOKEVIRTUAL,PINS,"getEnabledPins","()"+ARR,false);
        m.visitVarInsn(ASTORE,2);
        m.visitVarInsn(ILOAD,1);m.visitJumpInsn(IFNE,full);
        m.visitVarInsn(ALOAD,2);m.visitJumpInsn(IFNULL,full);
        m.visitVarInsn(ALOAD,0);m.visitFieldInsn(GETFIELD,ITEM,cache,ARR);
        m.visitVarInsn(ALOAD,2);m.visitJumpInsn(IF_ACMPNE,full);
        for(String flag:List.of("disableThrottle","disablePinCoalescing")){
            m.visitLdcInsn("gtnh284.ae2fc."+flag);
            m.visitMethodInsn(INVOKESTATIC,"java/lang/Boolean","getBoolean","(Ljava/lang/String;)Z",false);
            m.visitJumpInsn(IFNE,full);
        }
        // Periodic safety resync every ten normal pin checks.
        m.visitVarInsn(ALOAD,0);m.visitInsn(DUP);
        m.visitFieldInsn(GETFIELD,ITEM,age,"I");m.visitInsn(ICONST_1);m.visitInsn(IADD);
        m.visitInsn(DUP_X1);m.visitFieldInsn(PUTFIELD,ITEM,age,"I");
        m.visitIntInsn(BIPUSH,10);m.visitJumpInsn(IF_ICMPGE,full);
        m.visitInsn(RETURN);
        m.visitLabel(full);m.visitFrame(F_APPEND,1,new Object[]{ARR},0,null);
        m.visitVarInsn(ALOAD,0);m.visitVarInsn(ALOAD,2);m.visitFieldInsn(PUTFIELD,ITEM,cache,ARR);
        m.visitVarInsn(ALOAD,0);m.visitInsn(ICONST_0);m.visitFieldInsn(PUTFIELD,ITEM,age,"I");
        sync(m);
    }
    public static void main(String[] args)throws Exception{
        var input=Path.of(args[0]);var output=Path.of(args[1]);
        var digest=MessageDigest.getInstance("SHA-256");
        require(HexFormat.of().formatHex(digest.digest(Files.readAllBytes(input))).equals("f424492fd54f1a8a4e804bf20c5160169952fd7c27788c8632c3cbb2fbcf49ea"));
        var classes=new TreeMap<String,ClassNode>();
        try(var zip=new ZipFile(input.toFile())){
            for(String name:List.of(ROOT,ITEM,NORMAL,EX,BUF)){
                var node=read(zip.getInputStream(zip.getEntry(name+".class")).readAllBytes());
                require(node.name.equals(name));classes.put(name,node);
            }
        }
        var item=classes.get(ITEM);
        promote(item,classes.get(NORMAL),classes.get(EX));
        pins(classes.get(ROOT),item);buffer(classes.get(BUF));
        for(var c:classes.values()){
            var cw=new ClassWriter(ClassWriter.COMPUTE_MAXS);
            c.accept(cw);var bytes=cw.toByteArray();
            for(var m:read(bytes).methods)new Analyzer<>(new BasicVerifier()).analyze(c.name,m);
            var dest=output.resolve(c.name+".class");
            Files.createDirectories(dest.getParent());Files.write(dest,bytes,StandardOpenOption.CREATE_NEW);
        }
    }
}
