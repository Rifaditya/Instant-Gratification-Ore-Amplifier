package net.instantgratification.oreamplifier.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.instantgratification.oreamplifier.OreAmplifierFabric;
import net.instantgratification.oreamplifier.OreLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(OreFeature.class)
public class OreFeatureMixin {

    @ModifyExpressionValue(method = "place", at = @At(value = "FIELD", target = "Lnet/minecraft/world/level/levelgen/feature/OreFeature;size:I"))
    private int modded$scaleOreVeinSize(int originalSize, WorldGenLevel level, ChunkGenerator chunkGenerator, RandomSource random, BlockPos origin) {
        if (level != null && OreAmplifierFabric.IG_ORE_VEIN_SIZE != null) {
            try {
                ServerLevel serverLevel = level.getLevel();
                if (serverLevel != null) {
                    int multiplier = serverLevel.getGameRules().get(OreAmplifierFabric.IG_ORE_VEIN_SIZE);
                    return OreLogic.scaleVeinSize(originalSize, multiplier);
                }
            } catch (Exception ignored) {
                // Fallback gracefully to original vein size if level/gamerules not available
            }
        }
        return originalSize;
    }
}
