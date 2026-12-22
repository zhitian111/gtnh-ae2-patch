import java.lang.classfile.*;
import java.lang.constant.ClassDesc;
import java.nio.file.*;
import java.util.zip.ZipFile;
import static java.lang.constant.ConstantDescs.*;

/** Preserve the actual demand method, replacing the surrounding game with a tiny fixture. */
public class PowerFixture {
    public static void main(String[] args) throws Exception {
        String entry = "appeng/tile/networking/TileController.class";
        ClassFile cf = ClassFile.of();
        try (var jar = new ZipFile(args[0])) {
            ClassModel original = cf.parse(jar.getInputStream(jar.getEntry(entry)).readAllBytes());
            var parent = ClassDesc.of("appeng.tile.grid.AENetworkPowerTile");
            if (!original.superclass().orElseThrow().asSymbol().equals(parent)) throw new AssertionError();
            var method = original.methods().stream().filter(m ->
                m.methodName().equalsString("getFunnelPowerDemand") && m.methodType().equalsString("(D)D")
            ).findFirst().orElseThrow();
            byte[] test = cf.build(original.thisClass().asSymbol(), c -> {
                c.withVersion(ClassFile.JAVA_8_VERSION, 0).withSuperclass(parent);
                c.withMethodBody(INIT_NAME, MTD_void, ClassFile.ACC_PUBLIC,
                    b -> b.aload(0).invokespecial(parent, INIT_NAME, MTD_void).return_());
                c.withMethod("getFunnelPowerDemand", method.methodTypeSymbol(), ClassFile.ACC_PUBLIC,
                    m -> m.with(method.code().orElseThrow()));
            });
            Path target = Path.of(args[1], entry);
            Files.createDirectories(target.getParent());
            Files.write(target, test);
        }
    }
}
