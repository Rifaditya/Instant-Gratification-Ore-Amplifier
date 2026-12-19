# 📋 Ore Amplifier (MC 26.1.2) Release Queue & Backlog

This file tracks release candidates for Minecraft 26.1.2.

## 🚀 Published & Backlog Queue

- [ ] **1.4.0+26.1.2** (2026-12-19) - Root-code fix and worldgen optimization: replaced `WorldData.getGameRules()` with `SERVER_STARTED` `server.getGameRules()`, eliminated mid-worldgen dynamic GameRule registry unfreezing, activated `PlacedFeature` blacklist tags, fixed stale `/oreamp status` and post-reload save callback, hardened config concurrency/null safety, and added `SERVER_STOPPED` cleanup (`[BL-OA-015]`).
- [x] **1.3.23+26.1.2** (2026-10-29) - Migrated to Universal Brigadier Command Framework and reactive GameRuleCommandBridge ([BL-OA-004]).
- [SUPERSEDED] **1.3.22+26.1.2** (2026-10-28) - Adopted 5-pillar testing harness and saturated arithmetic guards ([BL-OA-003]).
- [SUPERSEDED] **1.3.21+26.1.2** (2026-10-22) - Modern Sovereign Anchor Port: MC 26.1.2 ([BL-OA-006]) with Fabric Loom 1.15.5, Java 25, DasikLibrary 1.11.2, and Pillar 5 Sidedness Contract verification.
