package net.instantgratification.oreamplifier.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.Optional;
import java.util.function.Consumer;
import net.instantgratification.oreamplifier.OreLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.RepeatingPlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RepeatingPlacement.class)
public interface RepeatingPlacementMixin {

    @ModifyExpressionValue(
        method = "modify",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/placement/RepeatingPlacement;count(Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;)I")
    )
    private int modded$amplifyCount(int originalCount, PlacementContext context, RandomSource random, BlockPos origin, Consumer<BlockPos> output) {
        if (context == null) {
            return originalCount;
        }
        WorldGenLevel worldGenLevel = context.getLevel();
        if (worldGenLevel == null) {
            return originalCount;
        }
        Optional<PlacedFeature> topFeatureOpt = context.topFeature();
        if (topFeatureOpt.isEmpty()) {
            return originalCount;
        }

        PlacedFeature placedFeature = topFeatureOpt.get();
        if (OreLogic.isBlacklistedPlacedFeature(context, placedFeature)) {
            return originalCount;
        }

        Identifier featureId = OreLogic.resolveFeatureId(placedFeature);
        if (featureId != null && OreLogic.shouldAmplify(featureId)) {
            ServerLevel serverLevel = worldGenLevel.getLevel();
            if (serverLevel == null) {
                return originalCount;
            }
            int multiplier = OreLogic.getMultiplier(featureId, serverLevel.getGameRules());
            if (multiplier == 100) {
                return originalCount;
            }
            int rawCount = OreLogic.getAmplifiedCount(originalCount, multiplier, random);
            if (rawCount != originalCount) {
                OreLogic.logAmplification(featureId, originalCount, rawCount, multiplier);
            }
            return rawCount;
        }

        return originalCount;
    }
}
