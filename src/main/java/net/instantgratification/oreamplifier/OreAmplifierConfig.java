package net.instantgratification.oreamplifier;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.dasik.social.api.config.ConfigHelper;
import net.dasik.social.api.config.ConfigOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class OreAmplifierConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("OreAmplifier");
    private static volatile OreAmplifierConfig INSTANCE = new OreAmplifierConfig();
    private static volatile Path CONFIG_PATH;

    public static final int VERSION = 1;
    public int configVersion = VERSION;

    @ConfigOption(
            category = "general",
            group = "options",
            min = 1,
            max = 1000,
            step = 10,
            slider = true,
            syncGameRule = true,
            gameRuleName = "ig:ore_vanilla_global",
            nameKey = "config.ore-amplifier.vanillaGlobalMultiplier",
            descriptionKey = "config.ore-amplifier.vanillaGlobalMultiplier.description"
    )
    public volatile int vanillaGlobalMultiplier = 200;

    @ConfigOption(
            category = "general",
            group = "options",
            min = 1,
            max = 1000,
            step = 10,
            slider = true,
            syncGameRule = true,
            gameRuleName = "ig:ore_modded_global",
            nameKey = "config.ore-amplifier.moddedGlobalMultiplier",
            descriptionKey = "config.ore-amplifier.moddedGlobalMultiplier.description"
    )
    public volatile int moddedGlobalMultiplier = 120;

    @ConfigOption(
            category = "general",
            group = "options",
            min = 100,
            max = 500,
            step = 10,
            slider = true,
            syncGameRule = true,
            gameRuleName = "ig:ore_vein_size_multiplier",
            nameKey = "config.ore-amplifier.veinSizeMultiplier",
            descriptionKey = "config.ore-amplifier.veinSizeMultiplier.description"
    )
    public volatile int veinSizeMultiplier = 100;

    public volatile Map<String, Integer> perOreMultipliers = new ConcurrentHashMap<>();

    public int getOreOverride(String oreId) {
        if (oreId == null) {
            return -1;
        }
        Map<String, Integer> map = this.perOreMultipliers;
        if (map == null) {
            return -1;
        }
        Integer value = map.get(oreId);
        return value != null ? value : -1;
    }

    public synchronized void setOreOverride(String oreId, int multiplier) {
        if (oreId == null) {
            return;
        }
        ensureConcurrentOverrides();
        if (multiplier <= 0 || multiplier == 100) {
            perOreMultipliers.remove(oreId);
        } else {
            perOreMultipliers.put(oreId, multiplier);
        }
    }

    public synchronized void ensureConcurrentOverrides() {
        Map<String, Integer> map = this.perOreMultipliers;
        if (map == null) {
            this.perOreMultipliers = new ConcurrentHashMap<>();
        } else if (!(map instanceof ConcurrentHashMap<?, ?>)) {
            ConcurrentHashMap<String, Integer> concurrent = new ConcurrentHashMap<>();
            for (Map.Entry<String, Integer> entry : map.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    concurrent.put(entry.getKey(), entry.getValue());
                }
            }
            this.perOreMultipliers = concurrent;
        }
    }

    public static synchronized void load(Path configDir) {
        CONFIG_PATH = configDir.resolve("ore-amplifier.json");
        OreAmplifierConfig loaded = ConfigHelper.load(
                CONFIG_PATH,
                INSTANCE,
                OreAmplifierConfig.class,
                VERSION,
                config -> config.configVersion,
                (config, ver) -> config.configVersion = ver,
                null,
                LOGGER
        );
        if (loaded == null) {
            loaded = new OreAmplifierConfig();
        }
        loaded.ensureConcurrentOverrides();
        loaded.pruneDefaults();
        INSTANCE = loaded;
    }

    public static synchronized void save() {
        Path path = CONFIG_PATH;
        if (path == null) {
            return;
        }
        OreAmplifierConfig current = INSTANCE;
        current.pruneDefaults();
        ConfigHelper.save(path, current, LOGGER);
    }

    public synchronized void pruneDefaults() {
        ensureConcurrentOverrides();
        perOreMultipliers.entrySet().removeIf(e -> e.getValue() == null || e.getValue() <= 0 || e.getValue() == 100);
    }

    public static OreAmplifierConfig get() {
        return INSTANCE;
    }
}
