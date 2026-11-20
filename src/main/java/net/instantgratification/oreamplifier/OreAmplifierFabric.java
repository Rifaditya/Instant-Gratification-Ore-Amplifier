// Copyright (C) 2026 Dasik (Rifaditya) | GNU GPLv3
package net.instantgratification.oreamplifier;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.gamerule.v1.CustomGameRuleCategory;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.GameRules;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.dasik.social.api.gamerule.DynamicGameRuleManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class OreAmplifierFabric implements ModInitializer {
    public static final String MOD_ID = "ore-amplifier";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static MinecraftServer SERVER_INSTANCE;

    // Static GameRule handles registered at init time
    public static CustomGameRuleCategory ORE_AMPLIFIER_CATEGORY;
    public static GameRules.Key<GameRules.IntegerValue> IG_ORE_VANILLA_GLOBAL;
    public static GameRules.Key<GameRules.IntegerValue> IG_ORE_MODDED_GLOBAL;
    public static GameRules.Key<GameRules.IntegerValue> IG_ORE_VEIN_SIZE;

    @Override
    public void onInitialize() {
        LOGGER.info("Ore Amplifier Initializing (1.21.1 Native)...");

        // Load global JSON configuration
        OreAmplifierConfig.load(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir());

        // Register custom GameRule category
        ORE_AMPLIFIER_CATEGORY = DynamicGameRuleManager
                .registerCategory(ResourceLocation.fromNamespaceAndPath("minecraft", "ore_amplifier"), Component.translatable("gamerule.category.minecraft.ore_amplifier"));

        // Register global fallback rules
        IG_ORE_VANILLA_GLOBAL = DynamicGameRuleManager.integerRule("ig:ore_vanilla_global", ORE_AMPLIFIER_CATEGORY, OreAmplifierConfig.get().vanillaGlobalMultiplier)
                .range(1, 1000)
                .name("Vanilla Ore Multiplier")
                .description("Global multiplier for vanilla ores. Default is 200 (2.0x).")
                .register();
        IG_ORE_MODDED_GLOBAL = DynamicGameRuleManager.integerRule("ig:ore_modded_global", ORE_AMPLIFIER_CATEGORY, OreAmplifierConfig.get().moddedGlobalMultiplier)
                .range(1, 1000)
                .name("Modded Ore Multiplier")
                .description("Global multiplier for modded ores. Default is 120 (1.2x).")
                .register();
        IG_ORE_VEIN_SIZE = DynamicGameRuleManager.integerRule("ig:ore_vein_size_multiplier", ORE_AMPLIFIER_CATEGORY, OreAmplifierConfig.get().veinSizeMultiplier)
                .range(100, 500)
                .name("Ore Vein Size Multiplier")
                .description("Multiplier for individual vein block volume. Default is 100 (1.0x).")
                .register();

        // Block-based pre-registration (catches modded ore blocks by name)
        // Filter aligned with OreLogic.shouldAmplify() to prevent ghost rules.
        BuiltInRegistries.BLOCK.stream().forEach(block -> {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            if (id != null && OreLogic.shouldAmplify(id)) {
                String ruleName = "ig:ore_" + id.getNamespace() + "_" + id.getPath();
                DynamicGameRuleManager.integerRule(ruleName, ORE_AMPLIFIER_CATEGORY, 100)
                        .range(0, 1000)
                        .name(OreLogic.generateReadableName(ruleName))
                        .description("Multiplier for " + id.getPath().replace('_', ' ') + ". Default is 100 (1x).")
                        .register();
            }
        });

        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            SERVER_INSTANCE = server;

            // Auto-heal: if global rules are 0 they would disable all generation; reset to normal
            if (server.getWorldData() != null) {
                GameRules rules = server.getWorldData().getGameRules();
                if (rules != null) {
                    if (rules.getInt(IG_ORE_VANILLA_GLOBAL) == 0) {
                        GameRules.IntegerValue r = rules.getRule(IG_ORE_VANILLA_GLOBAL);
                        if (r != null) {
                            r.set(200, server);
                            LOGGER.info("OreAmplifier: Auto-healed vanilla global multiplier to 200.");
                        }
                    }
                    if (rules.getInt(IG_ORE_MODDED_GLOBAL) == 0) {
                        GameRules.IntegerValue r = rules.getRule(IG_ORE_MODDED_GLOBAL);
                        if (r != null) {
                            r.set(120, server);
                            LOGGER.info("OreAmplifier: Auto-healed modded global multiplier to 120.");
                        }
                    }
                }
            }
        });

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            // Reload the config to catch any main menu customization
            OreAmplifierConfig.load(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir());

            // Write defaults to new worlds on initialization
            if (server.getWorldData() != null && !server.getWorldData().overworldData().isInitialized()) {
                GameRules rules = server.getWorldData().getGameRules();
                if (rules != null) {
                    GameRules.IntegerValue vr = rules.getRule(IG_ORE_VANILLA_GLOBAL);
                    if (vr != null) vr.set(OreAmplifierConfig.get().vanillaGlobalMultiplier, server);
                    GameRules.IntegerValue mr = rules.getRule(IG_ORE_MODDED_GLOBAL);
                    if (mr != null) mr.set(OreAmplifierConfig.get().moddedGlobalMultiplier, server);
                    LOGGER.info("OreAmplifier: Initialized new world GameRules from config template.");
                }
            }
        });

        // Initialize Universal Brigadier Command Suite via ModCommandDispatcher
        OreCommand.init();
    }
}
