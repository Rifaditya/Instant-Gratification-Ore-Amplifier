package net.instantgratification.oreamplifier;

import com.mojang.brigadier.CommandDispatcher;
import java.util.List;
import java.util.Map;
import net.dasik.social.api.command.GameRuleCommandBridge;
import net.dasik.social.api.command.ModCommandDispatcher;
import net.dasik.social.api.command.UniversalCommandRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.gamerules.GameRules;

public final class OreCommand {
    public static final String ROOT_LITERAL = "oreamp";
    public static final String MOD_NAME = "Ore Amplifier";

    private static volatile GameRuleCommandBridge activeBridge;

    private OreCommand() {}

    public static void init() {
        ModCommandDispatcher.init();
        activeBridge = createBridge();
        ModCommandDispatcher.registerSuite(ROOT_LITERAL, builder -> configureBuilder(builder, activeBridge));
    }

    public static UniversalCommandRegistry.Builder configureBuilder(UniversalCommandRegistry.Builder builder, GameRuleCommandBridge bridge) {
        return builder
            .withRootLiteral(ROOT_LITERAL)
            .withModName(MOD_NAME)
            .withBridge(bridge)
            .withStatusSupplier(level -> {
                OreAmplifierConfig cfg = OreAmplifierConfig.get();
                GameRules rules = (level != null) ? level.getGameRules() : null;
                int vanilla = (rules != null && OreAmplifierFabric.IG_ORE_VANILLA_GLOBAL != null)
                        ? rules.get(OreAmplifierFabric.IG_ORE_VANILLA_GLOBAL)
                        : cfg.vanillaGlobalMultiplier;
                int modded = (rules != null && OreAmplifierFabric.IG_ORE_MODDED_GLOBAL != null)
                        ? rules.get(OreAmplifierFabric.IG_ORE_MODDED_GLOBAL)
                        : cfg.moddedGlobalMultiplier;
                int veinSize = (rules != null && OreAmplifierFabric.IG_ORE_VEIN_SIZE != null)
                        ? rules.get(OreAmplifierFabric.IG_ORE_VEIN_SIZE)
                        : cfg.veinSizeMultiplier;
                Map<String, Integer> overrides = cfg.perOreMultipliers;
                int activeOverrides = overrides != null ? overrides.size() : 0;
                return List.of(
                    "Vanilla Global Multiplier: " + vanilla + "%",
                    "Modded Global Multiplier: " + modded + "%",
                    "Vein Size Multiplier: " + veinSize + "%",
                    "Custom Per-Ore Overrides: " + activeOverrides + " active"
                );
            })
            .withReloadAction(server -> {
                OreAmplifierConfig.load(FabricLoader.getInstance().getConfigDir());
                OreLogic.clearTagCaches();
                if (server != null) {
                    GameRules rules = server.getGameRules();
                    if (rules != null) {
                        OreAmplifierConfig current = OreAmplifierConfig.get();
                        if (OreAmplifierFabric.IG_ORE_VANILLA_GLOBAL != null) {
                            rules.set(OreAmplifierFabric.IG_ORE_VANILLA_GLOBAL, current.vanillaGlobalMultiplier, server);
                        }
                        if (OreAmplifierFabric.IG_ORE_MODDED_GLOBAL != null) {
                            rules.set(OreAmplifierFabric.IG_ORE_MODDED_GLOBAL, current.moddedGlobalMultiplier, server);
                        }
                        if (OreAmplifierFabric.IG_ORE_VEIN_SIZE != null) {
                            rules.set(OreAmplifierFabric.IG_ORE_VEIN_SIZE, current.veinSizeMultiplier, server);
                        }
                    }
                }
            })
            .withCustomSubcommand(Commands.literal("ore")
                .then(Commands.argument("ore", IdentifierArgument.id())
                    .suggests(SuggestionProviders.serverOnly((server, context, suggestionsBuilder) -> SuggestionContext.suggestResource(
                        BuiltInRegistries.BLOCK.keySet().stream().filter(OreLogic::shouldAmplify), suggestionsBuilder)))
                    .executes(context -> {
                        CommandSourceStack source = context.getSource();
                        Identifier id = IdentifierArgument.getId(context, "ore");
                        if (!OreLogic.shouldAmplify(id)) {
                            source.sendFailure(Component.literal("§c" + id + " is not recognized as an amplifiable ore block.§r"));
                            return 0;
                        }
                        GameRules rules = source.getServer().getGameRules();
                        int mult = OreLogic.getMultiplier(id, rules);
                        String details = OreLogic.getMultiplierDetails(id, rules);
                        source.sendSuccess(() -> Component.literal("§e[Ore Multiplier]§r §a" + id + "§r: §b" + mult + "%§r (" + details + ")"), false);
                        return 1;
                    })
                    .then(Commands.argument("multiplier", IntegerArgument.integer(0, 1000))
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .executes(context -> {
                            CommandSourceStack source = context.getSource();
                            Identifier id = IdentifierArgument.getId(context, "ore");
                            int val = IntegerArgument.getInteger(context, "multiplier");
                            if (!OreLogic.shouldAmplify(id)) {
                                source.sendFailure(Component.literal("§c" + id + " is not recognized as an amplifiable ore block.§r"));
                                return 0;
                            }
                            OreLogic.setMultiplier(id, val, source.getServer());
                            OreAmplifierConfig.get().setOreOverride(id.toString(), val);
                            OreAmplifierConfig.save();
                            source.sendSuccess(() -> Component.literal("§e[Ore Amplifier]§r Multiplier for §a" + id + "§r set to §b" + val + "%§r"), true);
                            return 1;
                        }))));
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        if (activeBridge == null) {
            activeBridge = createBridge();
        }
        configureBuilder(UniversalCommandRegistry.builder(ROOT_LITERAL, dispatcher), activeBridge).register();
    }

    public static GameRuleCommandBridge createBridge() {
        GameRuleCommandBridge bridge = new GameRuleCommandBridge();
        OreAmplifierConfig initial = OreAmplifierConfig.get();

        bridge.registerInteger("vanilla", OreAmplifierFabric.IG_ORE_VANILLA_GLOBAL, initial.vanillaGlobalMultiplier, 1, 1000);
        bridge.registerInteger("modded", OreAmplifierFabric.IG_ORE_MODDED_GLOBAL, initial.moddedGlobalMultiplier, 1, 1000);
        bridge.registerInteger("vein_size", OreAmplifierFabric.IG_ORE_VEIN_SIZE, initial.veinSizeMultiplier, 100, 500);

        bridge.setSaveCallback(server -> {
            // Always resolve the live config instance so writes after /oreamp reload are never lost.
            OreAmplifierConfig current = OreAmplifierConfig.get();

            Object v = bridge.getRuleEntry("vanilla") != null ? bridge.getRuleEntry("vanilla").getCurrentValue() : null;
            if (v instanceof Number n) {
                current.vanillaGlobalMultiplier = n.intValue();
            }

            Object m = bridge.getRuleEntry("modded") != null ? bridge.getRuleEntry("modded").getCurrentValue() : null;
            if (m instanceof Number n) {
                current.moddedGlobalMultiplier = n.intValue();
            }

            Object s = bridge.getRuleEntry("vein_size") != null ? bridge.getRuleEntry("vein_size").getCurrentValue() : null;
            if (s instanceof Number n) {
                current.veinSizeMultiplier = n.intValue();
            }

            OreAmplifierConfig.save();
        });

        return bridge;
    }

    public static GameRuleCommandBridge getBridge() {
        if (activeBridge == null) {
            activeBridge = createBridge();
        }
        return activeBridge;
    }
}
