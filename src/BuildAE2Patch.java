import java.io.*;
import java.lang.classfile.*;
import java.lang.classfile.instruction.*;
import java.lang.constant.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.zip.*;

/** Offline rewriter. Requires JDK 25. Never executes code from the supplied jar. */
public final class BuildAE2Patch {
    static final String HASH = "1601d33565f40478a073327ab50f76a127063b8917e3a192e302d54e0ac70a44";
    static final String NAME = "appliedenergistics2-rv3-beta-695-GTNH.jar";
    static final String CLASS = "appeng/crafting/MECraftingInventory.class";
    static final String HELPER = "appeng/crafting/GTNH284AutoSnapshot";
    static final String TRACKER = "appeng/helpers/MultiCraftingTracker.class";
    static final String IFACE = "appeng/crafting/GTNH284Interface";
    static final String GRID_ARGS = "Lappeng/api/networking/IGrid;Lappeng/api/networking/crafting/ICraftingGrid;Lappeng/api/networking/security/BaseActionSource;";
    static final String HANDLE = "(IJLappeng/api/storage/data/IAEItemStack;Lappeng/util/InventoryAdaptor;Lnet/minecraft/world/World;" + GRID_ARGS + ")Z";
    static final String SKIP = "(I" + GRID_ARGS + "Lappeng/api/storage/data/IAEItemStack;)Z";
    static final String PARAMS = "(Lappeng/api/storage/IMEMonitor;Lappeng/api/networking/security/BaseActionSource;";
    static final String CTOR = PARAMS + "ZZZ)V";
    static final String GUARD = PARAMS + "Lappeng/api/storage/data/IItemList;)Z";

    static final String CONTEXT = "appeng/crafting/v2/CraftingContext.class";
    // Initialize the JDK descriptor constants before parsing primitive descriptors on 25.0.1.
    static final ClassDesc OBJECT = ConstantDescs.CD_Object;
    static final ClassDesc INV = ClassDesc.of("appeng.crafting.MECraftingInventory");
    static final String CTX_CTOR = "(Lnet/minecraft/world/World;Lappeng/api/networking/IGrid;Lappeng/api/networking/security/BaseActionSource;)V";
    static final MethodTypeDesc PAIRED_CTOR = MethodTypeDesc.ofDescriptor(CTOR).insertParameterTypes(5, INV);
    static final MethodTypeDesc PAIR = MethodTypeDesc.ofDescriptor(GUARD).insertParameterTypes(3, INV);

    static final class Insert implements CodeTransform {
        final boolean paired;
        Insert(boolean paired) { this.paired = paired; }
        Label exit;
        int inserts, exits;
        public void accept(CodeBuilder b, CodeElement e) {
            // Reserve local 6 for the extra constructor parameter.
            if (paired && e instanceof LoadInstruction l && l.slot() >= 6)
                b.with(LoadInstruction.of(l.typeKind(), l.slot()+1));
            else if (paired && e instanceof StoreInstruction s && s.slot() >= 6)
                b.with(StoreInstruction.of(s.typeKind(), s.slot()+1));
            else if (paired && (e instanceof LocalVariable || e instanceof LocalVariableType)) return;
            else b.with(e);
            if (e instanceof FieldInstruction f && f.opcode() == Opcode.PUTFIELD &&
                    f.name().equalsString("localCache")) {
                ++inserts;
                exit = b.newLabel();
                if (paired) {
                    Label legacy = b.newLabel();
                    b.aload(6).ifnull(legacy)
                     .aload(6).getfield(INV, "target", ClassDesc.of("appeng.api.storage.IMEInventory"))
                     .aload(1).if_acmpne(legacy)
                     .aload(1).aload(2).aload(0).getfield(f.field()).aload(6)
                     .invokestatic(ClassDesc.ofInternalName(IFACE), "pair", PAIR)
                     .ifne(exit).labelBinding(legacy);
                }
                b.aload(1).aload(2).aload(0).getfield(f.field())
                 .invokestatic(ClassDesc.ofInternalName(HELPER), "tryFill", MethodTypeDesc.ofDescriptor(GUARD))
                 .ifne(exit);
            } else if (exit != null && e instanceof BranchInstruction j && j.opcode() == Opcode.GOTO) {
                // In the pinned constructor the loop backedge is immediately followed by this.par = null.
                ++exits;
                b.labelBinding(exit);
                exit = null;
            }
        }
    }
    // 695: after copying the request and setting its amount, only on the new-job path.
    // The tracker already handled outstanding futures, links and lack of inventory space.
    static final class Gate implements CodeTransform {
        boolean afterSize;
        int guards, starts;
        public void accept(CodeBuilder b, CodeElement e) {
            b.with(e);
            if (e instanceof InvokeInstruction i) {
                if (i.name().equalsString("setStackSize")) afterSize = true;
                if (i.name().equalsString("beginCraftingJob")) {
                    if (guards != 1) throw new IllegalStateException("Guard does not precede job");
                    ++starts;
                }
            } else if (afterSize && e instanceof Instruction op && op.opcode() == Opcode.POP) {
                afterSize = false;
                ++guards;
                Label proceed = b.newLabel();
                b.iload(1).aload(7).aload(8).aload(9).aload(11)
                 .invokestatic(ClassDesc.ofInternalName(IFACE), "skip", MethodTypeDesc.ofDescriptor(SKIP))
                 .ifeq(proceed).iconst_0().ireturn().labelBinding(proceed);
            }
        }
    }
    static byte[] gate(byte[] raw) {
        ClassFile cf = ClassFile.of();
        Gate g = new Gate();
        byte[] result = cf.transformClass(cf.parse(raw), ClassTransform.transformingMethodBodies(
                m -> m.methodName().equalsString("handleCrafting") && m.methodType().equalsString(HANDLE), g));
        if (g.guards != 1 || g.starts != 1 || g.afterSize) throw new IllegalStateException("Unexpected tracker layout");
        return result;
    }
    static final class SupplyFirst implements CodeTransform {
        int calls, items;
        public void accept(CodeBuilder b, CodeElement e) {
            if (e instanceof FieldInstruction f && f.opcode() == Opcode.PUTFIELD &&
                    f.name().equalsString("itemModel")) ++items;
            if (e instanceof InvokeInstruction i && i.opcode() == Opcode.INVOKESPECIAL &&
                    i.owner().asSymbol().equals(INV) && i.name().equalsString("<init>")
                    && i.type().equalsString(CTOR) && ++calls == 2) {
                if (items != 1) throw new IllegalStateException("itemModel not initialized");
                b.aload(0).getfield(ClassDesc.of("appeng.crafting.v2.CraftingContext"), "itemModel", INV)
                 .invokespecial(INV, "<init>", PAIRED_CTOR);
            } else b.with(e);
        }
    }
    static byte[] context(byte[] raw) {
        ClassFile cf = ClassFile.of();
        SupplyFirst s = new SupplyFirst();
        byte[] result = cf.transformClass(cf.parse(raw), ClassTransform.transformingMethodBodies(
                m -> m.methodName().equalsString("<init>") && m.methodType().equalsString(CTX_CTOR), s));
        if (s.calls != 2 || s.items != 1) throw new IllegalStateException("Unexpected context layout");
        return result;
    }
    static byte[] rewrite(byte[] raw) {
        ClassFile cf = ClassFile.of();
        ClassModel model = cf.parse(raw);
        Insert insert = new Insert(false), paired = new Insert(true);
        CodeModel original = model.methods().stream().filter(m -> m.methodName().equalsString("<init>")
                && m.methodType().equalsString(CTOR)).findFirst().orElseThrow().code().orElseThrow();
        byte[] result = cf.transformClass(model, ClassTransform.transformingMethodBodies(
                m -> m.methodName().equalsString("<init>") && m.methodType().equalsString(CTOR), insert)
                .andThen(ClassTransform.endHandler(cb -> cb.withMethodBody("<init>", PAIRED_CTOR,
                    ClassFile.ACC_PUBLIC | ClassFile.ACC_SYNTHETIC,
                    b -> b.transforming(paired, sink -> original.forEach(sink))))));
        if (paired.inserts != 1 || paired.exits != 1 || paired.exit != null)
            throw new IllegalStateException("Unexpected pair constructor layout");
        if (insert.inserts != 1 || insert.exits != 1 || insert.exit != null)
            throw new IllegalStateException("Unexpected constructor layout");
        return result;
    }
    // HashBasedItemList in 695 is final, the set is private final, putItemRecord is its only
    // insertion path. Keep a monotone 256-bit filter; even removed keys never clear a bit.
    // Hits (including collisions) always fall back to the unchanged fastutil lookup.
    static final String CELLS="appeng/util/item/HashBasedItemList.class";
    static final ClassDesc LIST=ClassDesc.of("appeng.util.item.HashBasedItemList");
    static final ClassDesc SNAP=ClassDesc.ofInternalName(HELPER);
    static final String STACK="Lappeng/api/storage/data/IAEItemStack;";
    static final MethodTypeDesc MARK=MethodTypeDesc.ofDescriptor("(I)V");
    static final ClassDesc LONG=ConstantDescs.CD_long;
    static final String MASK="gtnh284$mask";
    static final int PRIVATE=ClassFile.ACC_PRIVATE | ClassFile.ACC_SYNTHETIC;
    static void hook(CodeBuilder b,boolean add) {
        Label plain=b.newLabel();
        b.getstatic(SNAP,"CELLS",ConstantDescs.CD_boolean).ifeq(plain).aload(1).ifnull(plain);
        int slot=b.allocateLocal(TypeKind.INT);
        b.aload(1).invokevirtual(OBJECT,"hashCode",MethodTypeDesc.ofDescriptor("()I"))
         .ldc(0x9e3779b9).imul().dup().bipush(16).iushr().ixor().istore(slot);
        if (add) {
            b.aload(0).iload(slot).invokespecial(LIST,"gtnh284$mark",MARK);
        } else {
            for(int i=0;i<4;i++) {
                b.aload(0).getfield(LIST,MASK+i,LONG).iload(slot);
                if(i>0)b.bipush(i*6).iushr();
                b.lushr();
                if(i>0)b.land();
            }
            b.l2i().iconst_1().iand().ifne(plain).aconst_null().areturn();
        }
        b.labelBinding(plain);
    }
    static byte[] cells(byte[] raw) {
        ClassFile cf=ClassFile.of();
        ClassModel model=cf.parse(raw);
        long inserts=model.methods().stream().flatMap(m->m.code().stream()).flatMap(c->c.elementStream())
                .filter(e->e instanceof InvokeInstruction i && i.name().equalsString("add") &&
                        i.owner().asInternalName().endsWith("/ObjectOpenHashSet")).count();
        if(inserts!=1) throw new IllegalStateException("New set insertion path");
        int[] matches=new int[2];
        ClassTransform update=ClassTransform.transformingMethodBodies(
                m->m.methodName().equalsString("putItemRecord")&&m.methodType().equalsString("("+STACK+")V"),
                new CodeTransform(){
                    boolean started;
                    public void accept(CodeBuilder b, CodeElement e) {
                        if (!started) {started=true; matches[0]++; hook(b,true);}
                        b.with(e);
                    }
                });
        ClassTransform lookup=ClassTransform.transformingMethodBodies(
                m->m.methodName().equalsString("findPrecise")&&m.methodType().equalsString("("+STACK+")"+STACK),
                new CodeTransform(){
                    boolean started;
                    public void accept(CodeBuilder b, CodeElement e) {
                        if (!started) {started=true; matches[1]++; hook(b,false);}
                        b.with(e);
                    }
                });
        byte[] updated=cf.transformClass(model, update);
        byte[] scanned=cf.transformClass(cf.parse(updated),lookup);
        byte[] result=cf.transformClass(cf.parse(scanned),ClassTransform.endHandler(cb->{
            for(int i=0;i<4;i++)cb.withField(MASK+i,LONG,PRIVATE|ClassFile.ACC_VOLATILE);
            cb.withMethodBody("gtnh284$mark",MARK,PRIVATE|ClassFile.ACC_SYNCHRONIZED,b->{
                for(int i=0;i<4;i++) {
                    b.aload(0).dup().getfield(LIST,MASK+i,LONG).lconst_1().iload(1);
                    if(i>0)b.bipush(i*6).iushr();
                    b.lshl().lor().putfield(LIST,MASK+i,LONG);
                }
                b.return_();
            });
        }));
        if(matches[0]!=1||matches[1]!=1)throw new IllegalStateException("Unknown hash list "+Arrays.toString(matches));
        return result;
    }
    static byte[] powerDemand(byte[] original) {
        var cf = ClassFile.of();
        var grid = ClassDesc.of("appeng.api.networking.energy.IEnergyGrid");
        int[] hits = {0};
        var bytes = cf.transformClass(cf.parse(original), ClassTransform.transformingMethodBodies(
            m -> m.methodName().equalsString("getFunnelPowerDemand") && m.methodType().equalsString("(D)D"),
            (b, element) -> {
                b.with(element);
                if (element instanceof InvokeInstruction call
                        && call.owner().asInternalName().equals("appeng/me/helpers/AENetworkProxy")
                        && call.name().equalsString("getEnergy")
                        && call.typeSymbol().equals(MethodTypeDesc.of(grid))) {
                    // Keep the grid on the stack for the original finite path and its exception handler.
                    var ordinary = b.newLabel();
                    b.dup().invokeinterface(grid, "getHasInfiniteStore", MethodTypeDesc.of(ConstantDescs.CD_boolean))
                        .ifeq(ordinary).pop().dconst_0().dreturn().labelBinding(ordinary);
                    hits[0]++;
                }
            }));
        if (hits[0] != 1) throw new IllegalStateException("Expected exactly one controller grid lookup");
        return bytes;
    }

    static String sha(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
    static void add(ZipOutputStream out, String name, byte[] bytes) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        entry.setTimeLocal(LocalDateTime.of(2001, 1, 1, 0, 0));
        out.putNextEntry(entry);
        out.write(bytes);
        out.closeEntry();
    }
    static byte[] build(byte[] original) throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int changed = 0;
        try (ZipInputStream input = new ZipInputStream(new ByteArrayInputStream(original));
             ZipOutputStream output = new ZipOutputStream(buffer)) {
            for (ZipEntry e; (e = input.getNextEntry()) != null;) {
                byte[] data = input.readAllBytes();
                if (e.getName().equals(CLASS)) {
                    data = rewrite(data);
                    ++changed;
                } else if (e.getName().equals(TRACKER)) {
                    data = gate(data);
                    ++changed;
                } else if (e.getName().equals(CELLS)) {
                    data = cells(data);
                    ++changed;
                } else if (e.getName().equals("appeng/tile/networking/TileController.class")) {
                    data = powerDemand(data);
                    ++changed;
                } else if (e.getName().equals(CONTEXT)) {
                    data = context(data);
                    ++changed;
                }
                add(output, e.getName(), data);
            }
            for (String h : List.of(HELPER, IFACE)) {
                String resource = h.substring(h.lastIndexOf('/')) + ".bin";
                try (InputStream helper = Objects.requireNonNull(BuildAE2Patch.class.getResourceAsStream(resource))) {
                    add(output, h + ".class", helper.readAllBytes());
                }
            }
        }
        if (changed != 5) throw new IllegalStateException("Unexpected contents");
        return buffer.toByteArray();
    }
    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            System.err.println("Usage: java -jar BuildAE2Patch.jar <original-695.jar>");
            System.exit(2);
        }
        Path input = Path.of(args[0]);
        if (!Files.isRegularFile(input) || Files.size(input) > 64L*1024*1024)
            throw new IOException("Expected a regular AE2 jar");
        byte[] original = Files.readAllBytes(input);
        String hash = sha(original);
        if (!HASH.equals(hash))
            throw new IOException("Original AE2 SHA-256 mismatch, stopping. Found " + hash);
        Path cwd = Path.of(".").toRealPath();
        for (Path part : cwd) {
            if (part.toString().equalsIgnoreCase("mods")) throw new IOException("Run outside mods");
        }
        byte[] patched = build(original);
        Path dir = cwd.resolve("candidate-695");
        Files.createDirectory(dir);
        Path dest = dir.resolve(NAME);
        Files.write(dest, patched, StandardOpenOption.CREATE_NEW);
        System.out.println("Input verified. Created " + dest);
        System.out.println("Candidate SHA-256 " + sha(patched));
        System.out.println("Test copy only. Inventory mode is check. Infinite power shortcut is always enabled. See README.");
    }
}
