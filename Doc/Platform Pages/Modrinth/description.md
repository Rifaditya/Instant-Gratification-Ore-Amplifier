<p align="center">
  <a href="https://discord.gg/EV99bgAFqb"><img src="https://img.shields.io/badge/Discord-Join_Community-5865F2?style=for-the-badge&logo=discord&logoColor=white" alt="Join Discord"></a>
  <a href="https://modrinth.com/mod/fabric-api"><img src="https://img.shields.io/badge/Requires-Fabric_API-blue?style=for-the-badge&logo=fabric" alt="Requires Fabric API"></a>
  <a href="https://modrinth.com/mod/dasik-library"><img src="https://img.shields.io/badge/Requires-Dasik_Library-purple?style=for-the-badge" alt="Requires Dasik Library"></a>
  <img src="https://img.shields.io/badge/Environment-Server_&_Client-success?style=for-the-badge" alt="Server & Client">
  <img src="https://img.shields.io/badge/Language-Java_17_to_25-orange?style=for-the-badge&logo=java" alt="Java 17 to 25">
  <a href="https://rifaditya.github.io/DSRL/license.html"><img src="https://img.shields.io/badge/License-DSRL_v1.0-green?style=for-the-badge" alt="License DSRL v1.0"></a>
  <img src="https://img.shields.io/badge/Minecraft-1.20.1_to_26.3-brightgreen?style=for-the-badge" alt="Minecraft 1.20.1 to 26.3">
</p>

# Ore Amplifier

> **"Configurable ore placement multipliers for vanilla and modded veins in newly generated chunks."**

**Ore Amplifier** scales ore vein placement counts and optional vein cluster sizes during world generation using Fabric Mixins (`RepeatingPlacementMixin`, `RarityFilterMixin`, and `OreFeatureMixin`), controlled dynamically by global GameRules, per-ore overrides, and the `/oreamp` command suite.

Part of the **Instant Gratification Collection** — mods designed to respect the player's time.

> [!NOTE]
> **1 Jar 1 Version Policy & Dependencies:**
> - **1 Jar 1 Version Policy:** I build **1 dedicated JAR for each Minecraft version** (`1.20.1`, `1.21.1`, `1.21.11`, `26.1.2`, `26.2`, `26.3`). Download the build matching your Minecraft installation.
> - **Required Dependencies:** Requires **[Fabric API](https://modrinth.com/mod/fabric-api)** and **[Dasik Library](https://modrinth.com/mod/dasik-library)** (`>=1.4.0` on `1.20.1`–`1.21.11`, `>=1.11.2` on `26.1.2`–`26.3`).
> - **Server-Side Compatible:** Generated blocks are standard vanilla/modded blocks; clients joining servers do not need Ore Amplifier installed.

---

## Features

<p align="center">
  <img src="https://raw.githubusercontent.com/Rifaditya/Instant-Gratification-Ore-Amplifier/refs/heads/main/Images/image.png" alt="Dense Ore Generation Demonstration" width="85%"><br>
  <em>Amplified ore placement in newly generated chunks</em>
</p>

### Stochastic Vein Placement Scaling
- **Vanilla Default (`200%`):** Doubles average placement attempts for vanilla ores.
- **Modded Default (`120%`):** Scales compatible modded ore generation to `1.2x` by default.
- **Stochastic Rounding:** Fractional percentages (such as `150%` or `120%`) roll probabilistically for the fractional extra attempt per chunk.
- **Vein Size Multiplier (`100%`–`500%`):** Increases individual cluster size (`OreFeature.size`) when set above `100`.

### Automatic Modded Ore Discovery & Blacklists
- **Targeted Heuristic (`OreLogic.shouldAmplify`):** Automatically registers dynamic GameRules (`ig:ore_<namespace>_<path>`) for blocks matching ore naming conventions (`_ore`, `_ore_`, `ore_`, exact `ore`, or `minecraft` `debris`).
- **Datapack Blacklists & Built-In Guards:** Respects `#c:ore_amplifier_blacklist` and `#ore-amplifier:blacklist` on blocks and placed features, statically excludes `minecraft:amethyst_geode`, `minecraft:monster_room`, and `minecraft:monster_room_deep`, and restores `0` global multipliers to defaults (`200` / `120`) on startup.

<p align="center">
  <img src="https://raw.githubusercontent.com/Rifaditya/Instant-Gratification-Ore-Amplifier/refs/heads/main/Images/2026-02-21_01.36.22.png" alt="Native GameRules UI with Ore Amplifier Category" width="85%"><br>
  <em>Edit Game Rules screen showing categorized Ore Amplifier rules</em>
</p>

---

## Quick Reference Matrix

| Category | Vanilla Default | Default Rate | Range | GameRule |
| :--- | :---: | :---: | :---: | :--- |
| **Vanilla Ores Global** | `100%` | `200%` (`2.0x`) | `1–1000` | `ig:ore_vanilla_global` |
| **Modded Ores Global** | `100%` | `120%` (`1.2x`) | `1–1000` | `ig:ore_modded_global` |
| **Vein Size Multiplier** | `100%` | `100%` (`1.0x`) | `100–500` | `ig:ore_vein_size_multiplier` |
| **Per-Ore Dynamic Rules** | Inherits global | `100` (defers to global) | `0–1000` | `ig:ore_<namespace>_<path>` |

---

## In-Game Commands (`/oreamp`)

| Command | Description |
| :--- | :--- |
| `/oreamp help` | Displays command help and syntax. |
| `/oreamp status` | Prints current global multipliers and active overrides. |
| `/oreamp get <vanilla\|modded\|vein_size>` | Reads the active value for a global category. |
| `/oreamp set <vanilla\|modded\|vein_size> <val>` | Updates a global multiplier (OP Level 2). |
| `/oreamp ore <ore_id> [<0-1000>]` | Inspects or overrides a specific ore ID (`100` prunes/defers, `0` disables). |
| `/oreamp reset` | Resets multipliers to defaults (`200` / `120` / `100`). |
| `/oreamp reload` | Reloads `config/ore-amplifier.json` and syncs rules. |

---

## Configuration & Override Precedence

> [!IMPORTANT]
> **Config vs. GameRules Precedence:** Global settings (`vanillaGlobalMultiplier`, `moddedGlobalMultiplier`, `veinSizeMultiplier`) in `config/ore-amplifier.json` act as defaults for newly created worlds (and optional **ModMenu + YACL v3** singleplayer UI). However, explicit per-ore entries in JSON `perOreMultipliers` (or `/oreamp ore <ore_id>`) are checked **first** in `OreLogic.getMultiplier`, taking precedence over dynamic `ig:ore_*` GameRules.

---

## Operational Playbook

1. **Adjust Rates Live:** Use `/oreamp set vanilla 300` or `/oreamp ore minecraft:diamond_ore 400`.
2. **Generate New Chunks:** Ore changes affect **newly generated terrain**; explore beyond existing chunk borders (or prune unused chunks with an external world editor) to see updated veins.
3. **Exclude Custom Features:** Tag custom blocks or placed features under `#c:ore_amplifier_blacklist` or `#ore-amplifier:blacklist`.

---

## Recommended Sister Mods

- [**Magnet (Let Me Get That!)**](https://modrinth.com/mod/instant-gratification-magnet,-let-me-get-that!): Draws mined ores and XP orbs directly toward your player.
- [**Item Clumps**](https://modrinth.com/mod/ig-item-clumps): Merges ground drops into larger clumps during heavy mining runs.
- [**Durability Multiplier**](https://modrinth.com/mod/instant-gratification-durability-multiplier): Scales pickaxe and tool durability globally or per item type.

---

## Support & Credits

<p align="center">
  <a href="https://ko-fi.com/dasikigaijin/tip"><img src="https://img.shields.io/badge/Ko--fi-Support%20Me-FF5E5B?style=for-the-badge&logo=ko-fi&logoColor=white" alt="Ko-fi"></a>
  <a href="https://sociabuzz.com/dasikigaijin/tribe"><img src="https://img.shields.io/badge/SocioBuzz-Local_Support-7BB32E?style=for-the-badge" alt="SocioBuzz"></a>
  <a href="https://saweria.co/DasikIgaijinn"><img src="https://img.shields.io/badge/Saweria-Local_Support-FFA500?style=for-the-badge" alt="Saweria"></a>
</p>

> [!NOTE]
> **Indonesian Users:** SocioBuzz and Saweria support local payment methods (Gopay, OVO, Dana, etc.) if you want to support me without using PayPal or Ko-fi.

| Role / Property | Author / Link |
| :--- | :--- |
| **Creator / Author** | **Dasik** (Rifaditya) |
| **Community** | [Official Discord](https://discord.gg/EV99bgAFqb) |
| **Collection** | Instant Gratification Collection |
| **License** | [Dasik Source-on-Request License (DSRL v1.0)](https://rifaditya.github.io/DSRL/license.html) |
| **Documentation** | [Official Studio Docs](https://dasik-mc-studio.pages.dev/instant-gratification-ore-amplifier/) |

> [!IMPORTANT]
> **Modpack Permissions & Distribution:**<br>
> You are welcome to include this mod in any modpack on active official platforms. However, the mod file must be downloaded directly through official distribution channels (**Modrinth** or **CurseForge**). Re-uploading, mirroring, or redistributing the original mod JAR to third-party mirror sites, scraper portals, or unauthorized launchers is prohibited.
> <br><br>
> **License & Fork Guidelines (DSRL v1.0):**<br>
> This project is licensed under [**DSRL v1.0**](https://rifaditya.github.io/DSRL/license.html). Substantial forks or community ports must credit Dasik (Rifaditya), remain under **DSRL v1.0**, and use a distinct name, ID, and icon.<br>
> **Zero-change 1:1 re-uploads or clone forks without meaningful functional changes are not permitted.**

---

<p align="center">
  <strong>Made for the Minecraft community</strong><br>
  <em>Part of the Instant Gratification Collection</em><br>
  <em>Last updated: December 9, 2026</em><br>
  <em>Description last updated: December 9, 2026</em>
</p>
