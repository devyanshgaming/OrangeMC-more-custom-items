# OrangeCustomItems (OrangeMC) — 1.1.0

Paper plugin for Paper 1.21.5+ / Java 21. Uses vanilla Minecraft item materials and PersistentDataContainer IDs; no resource pack required.

## Included items

| Item ID | Display name | Base material | Ability |
|---|---|---|---|
| `triple_totem` | Triple Totem | Totem of Undying | Three offhand resurrection charges |
| `golden_apple_plus` | Golden Apple+ | Golden Apple | 4 absorption hearts for 2 minutes |
| `ender_pearl_plus` | Ender Pearl+ | Ender Pearl | 1.5x launch velocity, 12s cooldown |
| `recall_crystal` | Recall Crystal | Amethyst Shard | Save a location, then channel 5s to return; movement/damage cancels; 5m cooldown |
| `berserker_dust` | Berserker Dust | Blaze Powder | Strength II + Weakness I for 8s; 90s cooldown |
| `inferno_orb` | Inferno Orb | Fire Charge | 4-block radius, up to 6 damage (3 hearts), 3s fire, no block damage; 45s cooldown |

Cooldowns are per player and reset on server restart. Recall anchors are saved in the plugin config and persist across restarts. Recall teleports through Bukkit's normal teleport event so compatible protection plugins can cancel it; test region rules on your server.

## Build

Requires JDK 21 and Maven 3.9+ (or use the included GitHub Actions workflow).

```bash
mvn -B clean package
```

JAR output: `target/OrangeCustomItems-1.1.0.jar`.

## Install

1. Build/download the JAR from the GitHub Actions artifact.
2. Put it in the server's `plugins/` folder.
3. Restart the Paper server.
4. Check `/plugins` and the server console.

## Give items

Run as an operator or from console:

```text
oci give <player> triple_totem
oci give <player> golden_apple_plus
oci give <player> ender_pearl_plus
oci give <player> recall_crystal
oci give <player> berserker_dust
oci give <player> inferno_orb
```

Use these same commands as console rewards in SKCrates if that crate plugin supports console commands. The plugin does not automatically hook into a specific crate plugin; crate command syntax depends on the exact SKCrates plugin/version.

## Notes for live-server testing

- Test Ender Pearl+ with your region-protection plugin. It launches a standard Bukkit Ender Pearl projectile at 1.5x velocity; protection plugins should be checked for their normal pearl teleport restrictions.
- Recall Crystal stores one anchor per player. The anchor is cleared after a successful return. A failed/cancelled teleport does not consume the anchor or start its cooldown.
- Inferno Orb damages living entities within a spherical 4-block radius. The thrower is excluded. It does not create a world explosion or break blocks.
- Berserker Dust uses Weakness I as the offensive trade-off rather than removing an existing Resistance effect.
- Existing custom item identifiers for Triple Totem and Golden Apple+ are retained.
