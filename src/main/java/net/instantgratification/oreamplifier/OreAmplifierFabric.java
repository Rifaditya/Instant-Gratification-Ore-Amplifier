package net.instantgratification.oreamplifier;

import net.dasik.social.api.gamerule.DynamicGameRuleManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class OreAmplifierFabric implements ModInitializer {
    public static final String MOD_ID = "ore-amplifier";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static volatile MinecraftServer SERVER_INSTANCE;

    // Static GameRule handles registered at init time
    public static GameRuleCategory ORE_AMPLIFIER_CATEGORY;
    public static GameRule<Integer> IG_ORE_VANILLA_GLOBAL;
    public static GameRule<Integer> IG_ORE_MODDED_GLOBAL;
    public static GameRule<Integer> IG_ORE_VEIN_SIZE;

    @Override
    public void onInitialize() {
        LOGGER.info("Ore Amplifier Initializing...");

        // Load global JSON configuration
        OreAmplifierConfig.load(FabricLoader.getInstance().getConfigDir());

        // Register custom GameRule category
        ORE_AMPLIFIER_CATEGORY = DynamicGameRuleManager
                .registerCategory(Identifier.fromNamespaceAndPath("minecraft", "ore_amplifier"));

        // Register global fallback rules
        OreAmplifierConfig config = OreAmplifierConfig.get();
        IG_ORE_VANILLA_GLOBAL = DynamicGameRuleManager.integerRule("ig:ore_vanilla_global", ORE_AMPLIFIER_CATEGORY, config.vanillaGlobalMultiplier)
                .range(1, 1000)
                .name("Vanilla Ore Multiplier")
                .description("Global multiplier for vanilla ores. Default is 200 (2.0x).")
                .register();
        IG_ORE_MODDED_GLOBAL = DynamicGameRuleManager.integerRule("ig:ore_modded_global", ORE_AMPLIFIER_CATEGORY, config.moddedGlobalMultiplier)
                .range(1, 1000)
                .name("Modded Ore Multiplier")
                .description("Global multiplier for modded ores. Default is 120 (1.2x).")
                .register();
        IG_ORE_VEIN_SIZE = DynamicGameRuleManager.integerRule("ig:ore_vein_size_multiplier", ORE_AMPLIFIER_CATEGORY, config.veinSizeMultiplier)
                .range(100, 500)
                .name("Ore Vein Size Multiplier")
                .description("Multiplier for individual vein block volume. Default is 100 (1.0x).")
                .register();

        // Pre-register per-ore block rules using pure heuristics (tags are not bound during onInitialize).
        for (Block block : BuiltInRegistries.BLOCK) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(block);
            if (id != null && OreLogic.shouldAmplifyByHeuristic(id)) {
                String ruleName = OreLogic.getRuleKey(id);
                DynamicGameRuleManager.integerRule(ruleName, ORE_AMPLIFIER_CATEGORY, 100)
                        .range(0, 1000)
                        .name(DynamicGameRuleManager.generateReadableName(ruleName))
                        .description("Multiplier for " + id.getPath().replace('_', ' ') + ". Default is 100 (1x).")
                        .register();
            }
        }

        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            SERVER_INSTANCE = server;
        });

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            OreLogic.clearTagCaches();
            // Reload the config to catch any main menu customization
            OreAmplifierConfig.load(FabricLoader.getInstance().getConfigDir());

            GameRules rules = server.getGameRules();
            if (rules != null) {
                // Write defaults to new worlds on initialization
                boolean isNewWorld = server.getWorldData() != null
                        && server.getWorldData().overworldData() != null
                        && !server.getWorldData().overworldData().isInitialized();
                if (isNewWorld) {
                    OreAmplifierConfig current = OreAmplifierConfig.get();
                    if (IG_ORE_VANILLA_GLOBAL != null) {
                        rules.set(IG_ORE_VANILLA_GLOBAL, current.vanillaGlobalMultiplier, server);
                    }
                    if (IG_ORE_MODDED_GLOBAL != null) {
                        rules.set(IG_ORE_MODDED_GLOBAL, current.moddedGlobalMultiplier, server);
                    }
                    LOGGER.info("OreAmplifier: Initialized new world GameRules from config template.");
                }

                // Auto-heal: if global rules are <= 0 they would disable all generation; reset to normal
                if (IG_ORE_VANILLA_GLOBAL != null && rules.get(IG_ORE_VANILLA_GLOBAL) <= 0) {
                    rules.set(IG_ORE_VANILLA_GLOBAL, 200, server);
                    LOGGER.info("OreAmplifier: Auto-healed vanilla global multiplier to 200.");
                }
                if (IG_ORE_MODDED_GLOBAL != null && rules.get(IG_ORE_MODDED_GLOBAL) <= 0) {
                    rules.set(IG_ORE_MODDED_GLOBAL, 120, server);
                    LOGGER.info("OreAmplifier: Auto-healed modded global multiplier to 120.");
                }
            }
        });

        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
            if (success) {
                OreLogic.clearTagCaches();
            }
        });

        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            SERVER_INSTANCE = null;
            OreLogic.clearTagCaches();
        });

        // Initialize Universal Brigadier Command Suite via ModCommandDispatcher
        OreCommand.init();
    }
}
