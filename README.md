# Eternal Set (Fabric 1.21.11, Java 21)

One server-side jar, built by GitHub Actions:

| Jar | Install on | Needed? |
|---|---|---|
| `eternal-set-server-*.jar` | the **server** (also works in singleplayer) + Fabric API | yes |

Vanilla clients can join without installing this mod. The server handles the relic abilities and sends supported vanilla visual effects to players.

## Build (GitHub)
1. Unzip into your repo root, commit, push.
2. Actions tab -> "Build Eternal Set" -> download the `EternalSet-server-jar` artifact.
3. If the build fails, open the log and send me the compiler errors. **This project has not yet been compiled or tested**, so first-build errors are possible.

## Exact item format
Items are recognised by `minecraft:custom_data`:

    custom_data={eternal_relic:"<id>"}

| id | base item |
|---|---|
| `the_end_of_all_things` | netherite_helmet |
| `vardariyas_heart` | netherite_chestplate |
| `the_unspoken` | netherite_leggings |
| `hellstriders` | netherite_boots |
| `oblivion` | netherite_sword |
| `leviathan` | trident |
| `the_guardian` | shield |
| `eternity` | mace |

The key name `eternal_relic` is my choice (you gave only the ids); it matches your earlier project. Old ids `end_of_all_things` and `eternal_trident` are still accepted.

## Commands (op level 2)
    /eternalset give <players> <id|all>
    /eternalset data <id|all>      prints the exact /give command with all components
    /eternalset list
    /eternalset reset <players>    clears cooldowns, refills mana

Example: `/eternalset give @s oblivion`. `give` just runs a normal `/give ...[components]` (1.21.5+ syntax), so any error shows in chat. The complete component strings live in `RelicItems.java`.

## Stat notes / interpretations
* Percent stats: +900% speed = `add_multiplied_base 9`, +2800% submerged mining = `28`, -50% fall damage = `-0.5`.
* Armour attribute lists are exactly as you gave them (they replace netherite defaults).
* **Kept from your earlier agreed spec, missing from the pasted one** (delete in `RelicItems.java` if unwanted): helmet +2 Luck; chestplate +1 block break speed; OBLIVION +10% speed, +2 attack speed; LEVIATHAN +10% speed. Weapon base damage/speed are re-added because custom modifiers replace defaults.
* ETERNITY: custom_data + name only. No stats invented.
* Names bold, colours: helmet light purple, chestplate green, leggings blue, boots red, sword dark red, shield aqua, trident dark aqua, mace light purple. Lore lines are short ability summaries.

## Ability behaviour and choices
1. **Helmet**: Night Vision refreshed while worn; living entities within 30 blocks glow through walls (per-viewer packet); right-click a player = read-only inventory view; fights with players are tracked (glow at any distance in the same dimension + action-bar distance/arrow) until you kill them or die. Client jar adds boxes: players cyan, hostile orange, other green, chests/barrels/hoppers gold, lava/fire/magma/cactus/berry bush/wither rose/campfires/TNT red. Stealthed players (leggings) are hidden from ESP by design.
2. **Chestplate**: <4 HP after a *player* hit -> 5 zombie guardians (netherite, Protection IV, sword + mace, Vanishing curse, no drops), hunt only the attacker, can only damage the attacker, owner cannot hurt them, replaced every 1 s to stay at 5, removed when owner/target dies or leaves, on stop, and orphans on load. Wind-charge launch: spawns a real wind charge at their feet plus a fallback impulse, then swaps to the mace.
3. **Leggings**: sneaking = Invisibility without particles, armour/held items hidden by equipment packets, name tag hidden via a team (skipped if you are already in a team).
4. **Boots**: server grants vanilla double-tap flight; 10 s timer starts when flight starts; 30 s cooldown.
5. **OBLIVION**: sneak + right-click, 10 blocks, 7 s, 30 s cooldown. Mobs NoAI + no gravity, players locked in place with Slowness and cannot attack/use items/blocks, projectiles stop. State restored on expiry, unload, stop, and crash recovery.
6. **LEVIATHAN**: when the thrown trident lands or hits (or after 20 s) it is returned straight to your inventory from anywhere. Lightning strikes every living entity within 10 blocks **of you** (my reading of "on return"), you are spared lightning damage for 3 s.
7. **Guardian**: holding it (either hand) = immortal. 100 mana, -10/s while active, +2/s always, ends at 0, needs 10 mana to re-activate and a release of the shield after exhaustion. Void / `/kill` still kill (bypass-invulnerability).
8. **ETERNITY**: on a mace smash (fall > 1.5) shockwave radius 2-10 and force scale with damage; blocks break only if blast resistance < local power; never unbreakable blocks, spawn-protected, or blocks refused by `PlayerBlockBreakEvents.BEFORE` (claim mods).

## Status (honest checklist)
All 8 items and abilities are **implemented in code**. **Nothing is compiled or tested yet.** Highest compile/runtime risks include the `UUID`/`Tags` summon NBT for guardians, `Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)`, ThrownTrident weapon-item lookup, and whether a real wind charge lifts the guardian (fallback impulse included).
