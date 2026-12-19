package net.instantgratification.oreamplifier;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.dasik.social.api.gamerule.DynamicGameRuleManager;
import net.dasik.social.util.StochasticUtil;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementContext;

public class OreLogic {

    public static final TagKey<PlacedFeature> CONVENTION_BLACKLIST_FEATURE = TagKey.create(
            Registries.PLACED_FEATURE, Identifier.fromNamespaceAndPath("c", "ore_amplifier_blacklist"));
    public static final TagKey<PlacedFeature> MOD_BLACKLIST_FEATURE = TagKey.create(
            Registries.PLACED_FEATURE, Identifier.fromNamespaceAndPath("ore-amplifier", "blacklist"));

    public static final TagKey<Block> CONVENTION_BLACKLIST_BLOCK = TagKey.create(
            Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "ore_amplifier_blacklist"));
    public static final TagKey<Block> MOD_BLACKLIST_BLOCK = TagKey.create(
            Registries.BLOCK, Identifier.fromNamespaceAndPath("ore-amplifier", "blacklist"));

    private static final Set<Identifier> STATIC_BLACKLIST = Set.of(
            Identifier.fromNamespaceAndPath("minecraft", "amethyst_geode"),
            Identifier.fromNamespaceAndPath("minecraft", "monster_room"),
            Identifier.fromNamespaceAndPath("minecraft", "monster_room_deep"));

    private static final int MAX_CACHE_ENTRIES = 8192;
    private static final Map<Identifier, OreKeyMeta> META_CACHE = new ConcurrentHashMap<>();
    private static final Map<Identifier, Boolean> BLOCK_BLACKLIST_CACHE = new ConcurrentHashMap<>();
    private static final Map<Identifier, Boolean> PLACED_FEATURE_BLACKLIST_CACHE = new ConcurrentHashMap<>();
    private static final AtomicInteger LOG_COUNT = new AtomicInteger(0);

    private record OreKeyMeta(String idString, String ruleKey, boolean isVanilla, boolean heuristicMatch) {}

    private static OreKeyMeta computeMeta(Identifier id) {
        String namespace = id.getNamespace();
        String path = id.getPath();
        boolean isVanilla = namespace.equals("minecraft");
        boolean heuristicMatch = false;
        if (!STATIC_BLACKLIST.contains(id)) {
            boolean isOre = path.endsWith("_ore") || path.contains("_ore_") || path.startsWith("ore_")
                    || path.equals("ore");
            boolean isDebris = isVanilla && path.contains("debris");
            heuristicMatch = isOre || isDebris;
        }
        String idString = id.toString();
        String ruleKey = "ig:ore_" + namespace + "_" + path;
        return new OreKeyMeta(idString, ruleKey, isVanilla, heuristicMatch);
    }

    private static OreKeyMeta getMeta(Identifier id) {
        OreKeyMeta cached = META_CACHE.get(id);
        if (cached != null) {
            return cached;
        }
        OreKeyMeta computed = computeMeta(id);
        if (META_CACHE.size() < MAX_CACHE_ENTRIES) {
            META_CACHE.putIfAbsent(id, computed);
        }
        return computed;
    }

    /**
     * Clears tag-derived blacklist caches (called on server start/stop and datapack reload).
     */
    public static void clearTagCaches() {
        BLOCK_BLACKLIST_CACHE.clear();
        PLACED_FEATURE_BLACKLIST_CACHE.clear();
    }

    public static String getRuleKey(Identifier id) {
        return getMeta(id).ruleKey();
    }

    /**
     * Pure static blacklist + name heuristic check safe to call during early mod initialization
     * before datapack tags are bound.
     */
    public static boolean shouldAmplifyByHeuristic(Identifier id) {
        return id != null && getMeta(id).heuristicMatch();
    }

    /**
     * Returns true if the given PlacedFeature belongs to a configured blacklist tag
     * ({@code #c:ore_amplifier_blacklist} or {@code #ore-amplifier:blacklist}).
     */
    public static boolean isBlacklistedPlacedFeature(PlacementContext context, PlacedFeature placedFeature) {
        if (context == null || placedFeature == null) {
            return false;
        }
        WorldGenLevel level = context.getLevel();
        if (level == null) {
            return false;
        }
        Optional<Registry<PlacedFeature>> registryOpt = level.registryAccess().lookup(Registries.PLACED_FEATURE);
        if (registryOpt.isEmpty()) {
            return false;
        }
        Registry<PlacedFeature> registry = registryOpt.get();
        Optional<ResourceKey<PlacedFeature>> keyOpt = registry.getResourceKey(placedFeature);
        if (keyOpt.isEmpty()) {
            return false;
        }
        Identifier placedId = keyOpt.get().identifier();
        if (STATIC_BLACKLIST.contains(placedId)) {
            return true;
        }
        Boolean cached = PLACED_FEATURE_BLACKLIST_CACHE.get(placedId);
        if (cached != null) {
            return cached;
        }
        boolean blacklisted = false;
        var holderOpt = registry.get(placedId);
        if (holderOpt.isPresent()) {
            try {
                var holder = holderOpt.get();
                blacklisted = holder.is(CONVENTION_BLACKLIST_FEATURE) || holder.is(MOD_BLACKLIST_FEATURE);
            } catch (IllegalStateException e) {
                return false;
            }
        }
        if (PLACED_FEATURE_BLACKLIST_CACHE.size() < MAX_CACHE_ENTRIES) {
            PLACED_FEATURE_BLACKLIST_CACHE.putIfAbsent(placedId, blacklisted);
        }
        return blacklisted;
    }

    /**
     * Resolves the stable feature or primary ore block identifier for a PlacedFeature,
     * preserving backwards-compatible GameRule and config override keys.
     */
    public static Identifier resolveFeatureId(PlacedFeature placedFeature) {
        if (placedFeature == null) {
            return null;
        }
        var unwrappedKey = placedFeature.feature().unwrapKey();
        if (unwrappedKey.isPresent()) {
            return unwrappedKey.get().identifier();
        }
        ConfiguredFeature<?, ?> configured = placedFeature.feature().value();
        if (configured.feature() instanceof OreFeature && configured.config() instanceof OreConfiguration config) {
            if (!config.targetStates.isEmpty()) {
                return BuiltInRegistries.BLOCK.getKey(config.targetStates.get(0).state.getBlock());
            }
        }
        return null;
    }

    /**
     * Returns true if the given feature/block ID represents an ore that should be amplified.
     * Uses cached metadata and tag-blacklist lookups; falls back safely before tags bind.
     */
    public static boolean shouldAmplify(Identifier id) {
        if (id == null) {
            return false;
        }
        OreKeyMeta meta = getMeta(id);
        if (!meta.heuristicMatch()) {
            return false;
        }

        Boolean cachedBlacklisted = BLOCK_BLACKLIST_CACHE.get(id);
        if (cachedBlacklisted != null) {
            return !cachedBlacklisted;
        }

        boolean blacklisted = false;
        var blockOpt = BuiltInRegistries.BLOCK.get(id);
        if (blockOpt.isPresent()) {
            try {
                var blockHolder = blockOpt.get();
                blacklisted = blockHolder.is(CONVENTION_BLACKLIST_BLOCK) || blockHolder.is(MOD_BLACKLIST_BLOCK);
            } catch (IllegalStateException e) {
                // Tags not bound yet; avoid caching so lookups re-evaluate once bound.
                return true;
            }
        }
        if (BLOCK_BLACKLIST_CACHE.size() < MAX_CACHE_ENTRIES) {
            BLOCK_BLACKLIST_CACHE.putIfAbsent(id, blacklisted);
        }
        return !blacklisted;
    }

    /**
     * Returns the percent multiplier (100 = 1x) for the given feature ID without mutating registries.
     * Lookup order:
     * 1. JSON config per-ore override (lock-free ConcurrentHashMap read)
     * 2. Pre-registered specific GameRule override (read-only lookup via getIntRule)
     * 3. Global vanilla / modded GameRule fallback
     */
    public static int getMultiplier(Identifier featureId, GameRules rules) {
        if (featureId == null) {
            return 100;
        }
        OreKeyMeta meta = getMeta(featureId);

        int configOverride = OreAmplifierConfig.get().getOreOverride(meta.idString());
        if (configOverride >= 0) {
            return configOverride;
        }

        if (rules != null) {
            GameRule<Integer> dynamicRule = DynamicGameRuleManager.getIntRule(meta.ruleKey());
            if (dynamicRule != null) {
                int val = rules.get(dynamicRule);
                if (val != 100) {
                    return val;
                }
            }

            GameRule<Integer> globalRule = meta.isVanilla()
                    ? OreAmplifierFabric.IG_ORE_VANILLA_GLOBAL
                    : OreAmplifierFabric.IG_ORE_MODDED_GLOBAL;
            if (globalRule != null) {
                return rules.get(globalRule);
            }
        }
        return 100;
    }

    /**
     * Sets the multiplier for a specific feature ID by updating or registering its dynamic GameRule.
     * Intended for explicit main-thread command execution only (never worldgen hot paths).
     */
    public static boolean setMultiplier(Identifier featureId, int value, MinecraftServer server) {
        if (featureId == null || server == null) {
            return false;
        }
        String dynamicRuleName = getMeta(featureId).ruleKey();
        GameRule<Integer> dynamicRule = DynamicGameRuleManager.getIntRule(dynamicRuleName);
        if (dynamicRule == null) {
            dynamicRule = DynamicGameRuleManager.integerRule(
                    dynamicRuleName, OreAmplifierFabric.ORE_AMPLIFIER_CATEGORY, 100)
                    .range(0, 1000)
                    .name(DynamicGameRuleManager.generateReadableName(dynamicRuleName))
                    .description("Multiplier for " + featureId.getPath().replace('_', ' ') + ". Default is 100 (1x).")
                    .register();
        }
        if (dynamicRule != null) {
            server.getGameRules().set(dynamicRule, value, server);
            return true;
        }
        return false;
    }

    /**
     * Returns descriptive source info matching {@link #getMultiplier(Identifier, GameRules)} precedence.
     */
    public static String getMultiplierDetails(Identifier featureId, GameRules rules) {
        if (featureId == null) {
            return "Invalid Ore ID";
        }
        OreKeyMeta meta = getMeta(featureId);

        int configOverride = OreAmplifierConfig.get().getOreOverride(meta.idString());
        if (configOverride >= 0) {
            return configOverride + "% (Config Override)";
        }

        if (rules != null) {
            GameRule<Integer> dynamicRule = DynamicGameRuleManager.getIntRule(meta.ruleKey());
            if (dynamicRule != null) {
                int val = rules.get(dynamicRule);
                if (val != 100) {
                    return val + "% (Specific Override)";
                }
            }

            if (meta.isVanilla()) {
                int val = OreAmplifierFabric.IG_ORE_VANILLA_GLOBAL != null
                        ? rules.get(OreAmplifierFabric.IG_ORE_VANILLA_GLOBAL)
                        : 100;
                return val + "% (Global Vanilla Fallback)";
            } else {
                int val = OreAmplifierFabric.IG_ORE_MODDED_GLOBAL != null
                        ? rules.get(OreAmplifierFabric.IG_ORE_MODDED_GLOBAL)
                        : 100;
                return val + "% (Global Modded Fallback)";
            }
        }
        return meta.isVanilla() ? "100% (Global Vanilla Fallback)" : "100% (Global Modded Fallback)";
    }

    public static int getAmplifiedCount(int originalCount, int multiplierPercent, RandomSource random) {
        if (originalCount <= 0) {
            return originalCount;
        }
        if (multiplierPercent <= 0) {
            return 0;
        }
        int count = StochasticUtil.getAmplifiedCount(originalCount, multiplierPercent, random);
        return (count < 0) ? Integer.MAX_VALUE : count;
    }

    /**
     * Scales an ore vein size by multiplierPercent (> 100) using overflow-saturated double math.
     */
    public static int scaleVeinSize(int originalSize, int multiplierPercent) {
        if (originalSize <= 0 || multiplierPercent <= 100) {
            return originalSize;
        }
        long scaled = Math.round((double) originalSize * ((double) multiplierPercent / 100.0));
        if (scaled <= 0L) {
            return 1;
        }
        return (scaled >= Integer.MAX_VALUE) ? Integer.MAX_VALUE : (int) scaled;
    }

    public static void logAmplification(Identifier id, int original, int modified, int multiplier) {
        if (LOG_COUNT.getAndIncrement() < 10) {
            OreAmplifierFabric.LOGGER.info("OreAmplifier: Amplified {} from {} to {} (Mult: {}%)", id, original,
                    modified, multiplier);
        }
    }
}
