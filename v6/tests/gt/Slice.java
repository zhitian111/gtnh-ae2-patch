import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
public class Slice implements Opcodes {
    static final String NAME="gregtech/common/tileentities/machines/MTEHatchInputBusME";
    static byte[] read(String jar) throws Exception{
        try(var j=new JarFile(jar)){return j.getInputStream(j.getJarEntry(NAME+".class")).readAllBytes();}
    }
    public static void main(String[] args)throws Exception{
        var c=new ClassNode();
        byte[] input=read(args[0]);
        new ClassReader(input).accept(c,0);
        var wanted=Set.of("startRecipeProcessing","endRecipeProcessing","updateAllInformationSlots","func_70301_a","func_70299_a","updateInformationSlot","refreshItemList");
        c.methods.removeIf(m->!wanted.contains(m.name)&&!m.name.startsWith("mepulse$"));
        if(c.methods.size()<7)throw new AssertionError();
        c.interfaces.clear(); c.fields.removeIf(f->!f.name.startsWith("mepulse$")); c.innerClasses.clear();
        c.visibleAnnotations=null; c.invisibleAnnotations=null;c.signature=null;c.nestMembers=null;
        var ctor=new MethodNode(ACC_PUBLIC,"<init>","()V",null,null);
        ctor.visitVarInsn(ALOAD,0);ctor.visitMethodInsn(INVOKESPECIAL,c.superName,"<init>","()V",false);
        ctor.visitInsn(RETURN);ctor.visitMaxs(1,1);c.methods.add(ctor);
        var w=new ClassWriter(0);c.accept(w);
        var file=Path.of(args[1],NAME+".class");
        Files.createDirectories(file.getParent()); Files.write(file,w.toByteArray());
    }
}
