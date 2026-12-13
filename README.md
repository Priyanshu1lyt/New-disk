# Throwing Discs: Abilities (Fabric, Minecraft 1.21.11)

Addon that gives the five **existing** Throwing Discs a custom ability and new textures.
It does not copy, replace or rewrite any original class: throw, spin, ricochet, return and hover
come 100% from the original mod. This mod only hooks `ThrownDisc.hitEntity(...)` and
`ThrownDisc.onBlockContact(...)` through a Mixin (target by name, so the original jar is not needed to compile).

Requires: Minecraft 1.21.11, Java 21, Fabric Loader >= 0.18.4, Fabric API, and the original **Throwing Discs** jar.

## Disc -> ability (cooldowns are configurable)

| Disc (item id kept) | Texture | Ability | Cooldown |
|---|---|---|---|
| Copper | thunder_disc.png | Thunderstorm: 4 s of lightning around the hit point, never near the thrower (visual-only bolts + 5 dmg, max 8 strikes) | 30 s |
| Iron | effect_disc.png | Ultimate Effect: hit player gets Speed II, Jump Boost II, Invisibility for 20 s | 45 s |
| Gold | cage_disc.png | Obsidian Cage: floor/walls/roof around the target for 10 s, original blocks restored | 60 s |
| Diamond | healing_disc.png | Divine Healing: thrower +8 HP, Regeneration II 5 s, Absorption I 10 s | 45 s |
| Netherite | wind_disc.png | Wind Blast: 8 block radius knockback + shockwave, thrower not launched | 35 s |

Each thrown disc triggers at most once. Cooldowns are per player and per ability. Only players can trigger abilities.
Config file: `config/throwing_discs_abilities.properties` (created on first start).

## Build

GitHub Actions (`.github/workflows/build.yml`) builds the jar: Actions tab > latest run > artifact `throwing-discs-abilities`.
Locally: `gradle build` (JDK 21, Gradle 9.x). The jar is `build/libs/throwing-discs-abilities-1.0.0.jar`.
The textures live in `texture-data/*.png.b64` (base64) and are decoded into the jar at build time.

## Install

Put the original Throwing Discs jar + `throwing-discs-abilities-1.0.0.jar` + Fabric API in `mods/` (server and client).

## Status

Written without a compiler or Minecraft instance available, so it is **not compiled or tested yet**.
Known limits: cage blocks are restored on expiry and on clean server stop, but not after a hard crash.
