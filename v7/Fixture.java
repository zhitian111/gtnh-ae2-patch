import java.lang.classfile.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

// Transplant only the original data flow into the test hierarchy. Retain
// virtual dispatch through both real terminal overrides when present.
class Fixture {
    public static void main(String[] args) throws Exception {
        var cf = ClassFile.of();
        try (var zip = new ZipFile(args[0])) {
            for (var name : List.of("base/FCContainerMonitor", "ContainerCraftingWireless", "ContainerFluidPatternWireless", "ContainerFluidPatternExWireless", "SPacketMEUpdateBuffer", "ContainerItemMonitor", "ContainerFluidPatternTerminal", "ContainerFluidPatternTerminalEx")) {
                String file = "com/glodblock/github/client/gui/container/" + name + ".class";
                if (name.equals("SPacketMEUpdateBuffer")) file="com/glodblock/github/network/"+name+".class";
                var path = Path.of(args[1], file);
                var real = cf.parse(zip.getInputStream(zip.getEntry(file)).readAllBytes());
                var stub = cf.parse(path);
                var keep = name.equals("base/FCContainerMonitor") ? Set.of("onListUpdate","gtnh284$afterPins") : Set.of("processItemList", "postChange", "queueInventory","scheduleItemUpdate","lambda$scheduleItemUpdate$1", "gtnh284$processItemList", "gtnh284$postChange", "gtnh284$afterPins", "onListUpdate");
                if (!real.superclass().get().asSymbol().equals(stub.superclass().get().asSymbol()))
                    throw new AssertionError(name);
                var bytes = cf.transformClass(stub, new ClassTransform() {
                    public void accept(ClassBuilder b, ClassElement e) {
                        if (!(e instanceof MethodModel m && keep.contains(m.methodName().stringValue()))) b.with(e);
                    }
                    public void atEnd(ClassBuilder b) {
                        for (var field : real.fields())
                            if (field.fieldName().stringValue().startsWith("gtnh284$")) b.with(field);
                        for (var m : real.methods())
                            if (keep.contains(m.methodName().stringValue()))
                                b.withMethod(m.methodName().stringValue(), m.methodTypeSymbol(), m.flags().flagsMask(),
                                    mb -> mb.with(m.code().orElseThrow()));
                    }
                });
                Files.write(path, bytes);
            }
        }
    }
}
