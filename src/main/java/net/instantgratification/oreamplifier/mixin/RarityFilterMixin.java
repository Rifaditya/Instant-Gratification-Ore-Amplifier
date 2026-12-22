package net.instantgratification.oreamplifier.mixin;

import java.util.Optional;
import net.dasik.social.util.StochasticUtil;
import net.instantgratification.oreamplifier.OreLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RarityFilter.class)
public class RarityFilterMixin {

    @Shadow
    private int chance;

    @Inject(method = "shouldPlace", at = @At("HEAD"), cancellable = true)
    private void modded$amplifyRarity(PlacementContext context, RandomSource random, BlockPos origin, CallbackInfoReturnable<Boolean> cir) {
        if (this.chance <= 0 || context == null) {
            return;
        }
        WorldGenLevel worldGenLevel = context.getLevel();
        if (worldGenLevel == null) {
            return;
        }
        Optional<PlacedFeature> topFeatureOpt = context.topFeature();
        if (topFeatureOpt.isEmpty()) {
            return;
        }

        PlacedFeature placedFeature = topFeatureOpt.get();
        if (OreLogic.isBlacklistedPlacedFeature(context, placedFeature)) {
            return;
        }

        Identifier featureId = OreLogic.resolveFeatureId(placedFeature);
        if (featureId != null && OreLogic.shouldAmplify(featureId)) {
            ServerLevel serverLevel = worldGenLevel.getLevel();
            if (serverLevel == null) {
                return;
            }
            int multiplier = OreLogic.getMultiplier(featureId, serverLevel.getGameRules());
            if (multiplier != 100) {
                float baseProbability = 1.0F / (float) this.chance;
                boolean success = StochasticUtil.getAmplifiedProbability(baseProbability, multiplier, random);
                if (success) {
                    OreLogic.logAmplification(featureId, 1, Math.max(1, (int) ((multiplier / 100.0F) * this.chance)), multiplier);
                }
                cir.setReturnValue(success);
            }
        }
    }
}
