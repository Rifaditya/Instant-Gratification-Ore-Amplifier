package net.instantgratification.oreamplifier.test;

import net.instantgratification.oreamplifier.mixin.OreFeatureMixin;
import net.instantgratification.oreamplifier.mixin.RarityFilterMixin;
import net.instantgratification.oreamplifier.mixin.RepeatingPlacementMixin;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import net.minecraft.world.level.levelgen.placement.RepeatingPlacement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pillar 5: Sidedness, Lifecycle & Mixin Contract Verification Suite for Ore Amplifier.
 */
public class OreAmplifierSidednessContractTest {

    // Dynamic byte arrays to prevent constant pool self-matching (ERR-SELF-MATCH)
    private static final String CLIENT_SRC_FORBIDDEN = new String(new byte[]{
            110, 101, 116, 46, 109, 105, 110, 101, 99, 114, 97, 102, 116, 46, 99, 108, 105, 101, 110, 116, 46
    }); // "net.minecraft.client."

    private static final String BLAZE3D_SRC_FORBIDDEN = new String(new byte[]{
            99, 111, 109, 46, 109, 111, 106, 97, 110, 103, 46, 98, 108, 97, 122, 101, 51, 100, 46
    }); // "com.mojang.blaze3d."

    private static final String CLIENT_BYTECODE_FORBIDDEN = new String(new byte[]{
            110, 101, 116, 47, 109, 105, 110, 101, 99, 114, 97, 102, 116, 47, 99, 108, 105, 101, 110, 116, 47
    }); // "net/minecraft/client/"

    private static final String BLAZE3D_BYTECODE_FORBIDDEN = new String(new byte[]{
            99, 111, 109, 47, 109, 111, 106, 97, 110, 103, 47, 98, 108, 97, 122, 101, 51, 100, 47
    }); // "com/mojang/blaze3d/"

    private Path resolvePath(String relative) {
        Path direct = Paths.get(relative);
        if (Files.exists(direct)) {
            return direct;
        }
        Path sub2612 = Paths.get("Instant Gratification Collection/Ore Amplifier/Ore Amplifier v26.1.2/ore-amplifier", relative);
        if (Files.exists(sub2612)) {
            return sub2612;
        }
        Path cur = Paths.get("").toAbsolutePath();
        for (int i = 0; i < 5; i++) {
            Path check = cur.resolve(relative);
            if (Files.exists(check)) {
                return check;
            }
            if (cur.getParent() == null) break;
            cur = cur.getParent();
        }
        return direct;
    }

    @Test
    @DisplayName("Pillar 5: Common Non-Client Classes Contain Zero Client or Blaze3D References")
    void testNoClientReferencesInCommonCode() throws IOException {
        Path srcRoot = resolvePath("src/main/java");
        assertTrue(Files.exists(srcRoot), "src/main/java directory must exist at: " + srcRoot.toAbsolutePath());

        try (Stream<Path> stream = Files.walk(srcRoot)) {
            List<Path> javaFiles = stream.filter(p -> p.toString().endsWith(".java")).toList();
            assertFalse(javaFiles.isEmpty(), "Must find Java source files in: " + srcRoot);

            for (Path file : javaFiles) {
                String fileName = file.getFileName().toString();
                if (fileName.equals("OreAmplifierClient.java") || fileName.equals("ModMenuIntegration.java")) {
                    continue;
                }

                List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) {
                    String line = lines.get(i);
                    assertFalse(line.contains(CLIENT_SRC_FORBIDDEN) && !line.contains("@Environment"),
                            "Forbidden client reference found in non-client class " + fileName + ":" + (i + 1) + " -> " + line.trim());
                    assertFalse(line.contains(BLAZE3D_SRC_FORBIDDEN),
                            "Forbidden Blaze3D reference found in non-client class " + fileName + ":" + (i + 1) + " -> " + line.trim());
                }
            }
        }
    }

    @Test
    @DisplayName("Pillar 5: Common Non-Client Bytecode Contains Zero Constant Pool Client References")
    void testNoClientReferencesInBytecode() throws IOException {
        Path classesRoot = resolvePath("build/classes/java/main");
        if (!Files.exists(classesRoot)) {
            return;
        }

        try (Stream<Path> stream = Files.walk(classesRoot)) {
            List<Path> classFiles = stream.filter(p -> p.toString().endsWith(".class")).toList();
            for (Path classFile : classFiles) {
                String fileName = classFile.getFileName().toString();
                if (fileName.equals("OreAmplifierClient.class") || fileName.equals("ModMenuIntegration.class")) {
                    continue;
                }

                String raw = new String(Files.readAllBytes(classFile), StandardCharsets.ISO_8859_1);
                assertFalse(raw.contains(CLIENT_BYTECODE_FORBIDDEN),
                        "Forbidden client constant pool reference in bytecode: " + fileName);
                assertFalse(raw.contains(BLAZE3D_BYTECODE_FORBIDDEN),
                        "Forbidden Blaze3D constant pool reference in bytecode: " + fileName);
            }
        }
    }

    @Test
    @DisplayName("Pillar 5: DSRL v1.0 - No Stale Per-File Copyright or GPLv3 Line-1 Headers")
    void testNoStaleLicenseHeaders() throws IOException {
        Path[] roots = new Path[] {
                resolvePath("src/main/java"),
                resolvePath("src/test/java")
        };

        for (Path root : roots) {
            assertTrue(Files.exists(root), "Source root must exist: " + root.toAbsolutePath());
            try (Stream<Path> stream = Files.walk(root)) {
                List<Path> javaFiles = stream.filter(p -> p.toString().endsWith(".java")).toList();
                assertFalse(javaFiles.isEmpty(), "Java files must exist in: " + root);

                for (Path file : javaFiles) {
                    List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
                    assertFalse(lines.isEmpty(), "Java source file must not be empty: " + file);
                    String line1 = lines.get(0).trim();
                    assertFalse(line1.startsWith("// Copyright") || line1.contains("GNU GPLv3"),
                            "Stale per-file copyright/license header on line 1 in: " + file.toString().replace('\\', '/'));
                }
            }
        }
    }

    @Test
    @DisplayName("Pillar 5: Mixin Classes Match Target Class/Interface Kind")
    void testMixinTargetKindParity() {
        assertEquals(RepeatingPlacement.class.isInterface(), RepeatingPlacementMixin.class.isInterface(),
                "RepeatingPlacementMixin must match RepeatingPlacement interface/class kind");
        assertFalse(RepeatingPlacementMixin.class.isInterface(),
                "RepeatingPlacementMixin must be an abstract class on MC 26.1.2/26.2");
        assertEquals(OreFeature.class.isInterface(), OreFeatureMixin.class.isInterface(),
                "OreFeatureMixin must match OreFeature interface/class kind");
        assertFalse(OreFeatureMixin.class.isInterface(),
                "OreFeatureMixin must be a class");
        assertEquals(RarityFilter.class.isInterface(), RarityFilterMixin.class.isInterface(),
                "RarityFilterMixin must match RarityFilter interface/class kind");
        assertFalse(RarityFilterMixin.class.isInterface(),
                "RarityFilterMixin must be a class");
    }

    @Test
    @DisplayName("Pillar 5: Server Lifecycle Safety (No GameRules in SERVER_STARTING, Cleanup in SERVER_STOPPED)")
    void testServerLifecycleSafety() throws IOException {
        Path entrypoint = resolvePath("src/main/java/net/instantgratification/oreamplifier/OreAmplifierFabric.java");
        assertTrue(Files.exists(entrypoint), "OreAmplifierFabric.java must exist");
        String source = Files.readString(entrypoint, StandardCharsets.UTF_8);

        assertFalse(source.contains("getWorldData().getGameRules()"),
                "WorldData.getGameRules() must not be referenced anywhere in OreAmplifierFabric.java");

        int startingIdx = source.indexOf("ServerLifecycleEvents.SERVER_STARTING.register(");
        assertTrue(startingIdx >= 0, "SERVER_STARTING listener must be present");
        int startingEnd = source.indexOf("});", startingIdx);
        assertTrue(startingEnd > startingIdx, "SERVER_STARTING listener block must close cleanly");
        String startingBlock = source.substring(startingIdx, startingEnd);
        assertFalse(startingBlock.contains("getGameRules()"),
                "SERVER_STARTING must never call getGameRules() (ERR-20261120-001)");
        assertFalse(startingBlock.contains("overworld()"),
                "SERVER_STARTING must never call overworld() (ERR-20261120-001)");
        assertFalse(startingBlock.contains("getLevel("),
                "SERVER_STARTING must never call getLevel() (ERR-20261120-001)");

        assertTrue(source.contains("ServerLifecycleEvents.SERVER_STOPPED.register("),
                "SERVER_STOPPED listener must clear static SERVER_INSTANCE");
        assertTrue(source.contains("SERVER_INSTANCE = null;"),
                "SERVER_STOPPED must null out SERVER_INSTANCE to prevent server retention leaks");
        assertTrue(source.contains("ServerLifecycleEvents.END_DATA_PACK_RELOAD.register("),
                "END_DATA_PACK_RELOAD listener must invalidate tag caches");
        assertTrue(source.contains("OreLogic.clearTagCaches();"),
                "Lifecycle listeners must clear OreLogic tag caches");
    }
}
