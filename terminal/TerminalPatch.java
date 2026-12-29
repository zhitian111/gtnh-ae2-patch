import java.io.*;
import java.lang.classfile.*;
import java.lang.classfile.instruction.StoreInstruction;
import java.lang.constant.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.zip.*;
import static java.lang.constant.ConstantDescs.*;

/** Offline AE2FC 1.4.120 server patch. Run with JDK 25. */
public class TerminalPatch {
    static final String SHA = "eb28d4cd24934a1d69d4fc34d1e8022d968184d57f27a6706e54c1ba53a53b9a";
    static final String BASE = "com/glodblock/github/client/gui/container/";
    static final String FILE = "ae2fc-1.4.120-gtnh.jar";
    static final String METHOD = "processItemList";
    static final String LAST = "gtnh284$lastDisplayTick";
    static final String URGENT = "gtnh284$playerPending";
    static final ClassDesc PLAYER_SOURCE = ClassDesc.of("appeng.api.networking.security.PlayerSource");
    static final ClassDesc PLAYER = ClassDesc.of("net.minecraft.entity.player.EntityPlayer");
    static final MethodTypeDesc CHANGE = MethodTypeDesc.of(CD_void,
        ClassDesc.of("appeng.api.networking.storage.IBaseMonitor"), ClassDesc.of("java.lang.Iterable"),
        ClassDesc.of("appeng.api.networking.security.BaseActionSource"));
    static final ClassDesc SERVER = ClassDesc.of("net.minecraft.server.MinecraftServer");
    static final ClassDesc PARENT = ClassDesc.ofInternalName(BASE + "base/FCContainerEncodeTerminal");

    static byte[] patch(byte[] data) {
        var cf = ClassFile.of();
        var model = cf.parse(data);
        var self = model.thisClass().asSymbol();
        if (!model.superclass().orElseThrow().asSymbol().equals(PARENT)
                || model.methods().stream().anyMatch(m -> m.methodName().equalsString(METHOD) || m.methodName().equalsString("postChange")))
            throw new IllegalStateException("Unexpected terminal hierarchy");
        return cf.transformClass(model, new ClassTransform() {
            public void accept(ClassBuilder b, ClassElement e) { b.with(e); }
            public void atEnd(ClassBuilder b) {
                b.withField(LAST, CD_long, ClassFile.ACC_PRIVATE);
                b.withField(URGENT, CD_boolean, ClassFile.ACC_PRIVATE);
                // Let AE2FC consume the iterable once. Never re-enter storage during postChange.
                b.withMethodBody("postChange", CHANGE, ClassFile.ACC_PUBLIC, code -> {
                    var done = code.newLabel();
                    code.aload(0).aload(1).aload(2).aload(3).invokespecial(PARENT, "postChange", CHANGE)
                        .aload(3).instanceOf(PLAYER_SOURCE).ifeq(done)
                        .aload(0).getfield(self, "field_75149_d", CD_List)
                        .aload(3).checkcast(PLAYER_SOURCE).getfield(PLAYER_SOURCE, "player", PLAYER)
                        .invokeinterface(CD_List, "contains", MethodTypeDesc.of(CD_boolean, CD_Object))
                        .ifeq(done)
                        .aload(0).iconst_1().putfield(self, URGENT, CD_boolean)
                        .labelBinding(done).return_();
                });
                b.withMethodBody(METHOD, MTD_void, ClassFile.ACC_PROTECTED, code -> {
                    var skip = code.newLabel();
                    var refresh = code.newLabel();
                    var due = code.newLabel();
                    // Only gate the virtual display callback. Initial sync uses queueInventory.
                    code.ldc("gtnh284.ae2fc.disableThrottle")
                        .invokestatic(CD_Boolean, "getBoolean", MethodTypeDesc.of(CD_boolean, CD_String))
                        .ifne(refresh)
                        .invokestatic(SERVER, "func_71276_C", MethodTypeDesc.of(SERVER))
                        .invokevirtual(SERVER, "func_71259_af", MethodTypeDesc.of(CD_int))
                        .istore(1)
                        .aload(0).getfield(self, URGENT, CD_boolean).ifne(due)
                        .iload(1).bipush((byte) 7).iand().ifne(skip)
                        // Zero means uninitialized. Offset the signed server tick into a nonzero long.
                        .labelBinding(due).iload(1).i2l().ldc(1L << 32).ladd().lstore(2)
                        .aload(0).getfield(self, LAST, CD_long).lload(2).lcmp().ifeq(skip)
                        .aload(0).lload(2).putfield(self, LAST, CD_long)
                        // A later notification in this tick stays pending for the next update.
                        .labelBinding(refresh)
                        .aload(0).iconst_0().putfield(self, URGENT, CD_boolean)
                        .aload(0).invokespecial(PARENT, METHOD, MTD_void)
                        .labelBinding(skip).return_();
                });
            }
        });
    }

    static final String BUFFER = "com/glodblock/github/network/SPacketMEUpdateBuffer.class";
    static final ClassDesc CONTAINER = ClassDesc.of("net.minecraft.inventory.Container");
    static final ClassDesc SET = ClassDesc.of("java.util.LinkedHashSet");
    static final ClassDesc ITER = ClassDesc.of("java.util.Iterator");

    // The stock buffer uses a set keyed by item identity. Drop older copies only
    // for these two open windows, inside the original synchronized block.
    static byte[] bufferPatch(byte[] data) {
        var cf = ClassFile.of();
        int[] sites = {0};
        var bytes = cf.transformClass(cf.parse(data), ClassTransform.transformingMethodBodies(
            m -> m.methodName().equalsString("scheduleItemUpdate")
                && m.methodType().equalsString("(Lnet/minecraft/entity/player/EntityPlayerMP;Ljava/util/List;)V"),
            (b, element) -> {
                b.with(element);
                if (!(element instanceof StoreInstruction store && store.slot()==3)) return;
                sites[0]++;
                var done = b.newLabel();
                var selected = b.newLabel();
                var loop = b.newLabel();
                int iterator = b.allocateLocal(TypeKind.REFERENCE);
                b.aload(3).invokevirtual(SET, "isEmpty", MethodTypeDesc.of(CD_boolean)).ifne(done)
                    .aload(0).getfield(PLAYER, "field_71070_bA", CONTAINER)
                    .instanceOf(ClassDesc.ofInternalName(BASE+"ContainerFluidPatternTerminal")).ifne(selected)
                    .aload(0).getfield(PLAYER, "field_71070_bA", CONTAINER)
                    .instanceOf(ClassDesc.ofInternalName(BASE+"ContainerFluidPatternTerminalEx")).ifeq(done)
                    .labelBinding(selected)
                    .ldc("gtnh284.ae2fc.disableThrottle")
                    .invokestatic(CD_Boolean,"getBoolean",MethodTypeDesc.of(CD_boolean, CD_String)).ifne(done)
                    .aload(1).invokeinterface(CD_List,"iterator",MethodTypeDesc.of(ITER)).astore(iterator)
                    .labelBinding(loop)
                    .aload(iterator).invokeinterface(ITER,"hasNext",MethodTypeDesc.of(CD_boolean)).ifeq(done)
                    .aload(3).aload(iterator).invokeinterface(ITER,"next",MethodTypeDesc.of(CD_Object))
                    .invokevirtual(SET,"remove",MethodTypeDesc.of(CD_boolean, CD_Object)).pop()
                    .goto_(loop).labelBinding(done);
            }));
        if (sites[0]!=1) throw new IllegalStateException("Expected one item buffer");
        return bytes;
    }

    static String hash(byte[] data) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
    }
    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("Expected original AE2FC jar and new output directory");
        var src = Path.of(args[0]);
        if (Files.size(src) > 8_000_000) throw new IOException("Oversize input");
        var input = Files.readAllBytes(src);
        if (!SHA.equals(hash(input))) throw new IOException("Expected stock AE2FC 1.4.120");
        var dir = Path.of(args[1]).toAbsolutePath().normalize();
        for (var part : dir.getParent().toRealPath().resolve(dir.getFileName()))
            if (part.toString().equalsIgnoreCase("mods")) throw new IOException("Build outside mods");
        var targets = new HashSet<>(List.of(BUFFER, BASE + "ContainerFluidPatternTerminal.class",
            BASE + "ContainerFluidPatternTerminalEx.class"));
        var buffer = new ByteArrayOutputStream();
        try (var in = new ZipInputStream(new ByteArrayInputStream(input)); var out = new ZipOutputStream(buffer)) {
            for (ZipEntry e; (e = in.getNextEntry()) != null;) {
                var data = in.readAllBytes();
                if (targets.remove(e.getName())) data = e.getName().equals(BUFFER) ? bufferPatch(data) : patch(data);
                var z = new ZipEntry(e.getName());
                z.setTimeLocal(LocalDateTime.of(2001, 1, 1, 0, 0));
                out.putNextEntry(z);
                out.write(data);
                out.closeEntry();
            }
        }
        if (!targets.isEmpty()) throw new IOException("Missing terminal");
        Files.createDirectory(dir);
        var bytes = buffer.toByteArray();
        Files.write(dir.resolve(FILE), bytes, StandardOpenOption.CREATE_NEW);
        System.out.println(hash(bytes) + "  " + FILE);
    }
}
