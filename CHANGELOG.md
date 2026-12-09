# Changelog

## 1.0.9

- Tuned the Hikari pool for database restarts: no minimum idle connection, 60 second idle timeout and 10 minute max lifetime.
- Transient connection failures during pet sync polling are now logged at INFO with an automatic retry instead of a warning.
- Reduces stale connection warnings when MariaDB is restarted or upgraded.

## 1.0.8

- Added StackMob integration: pets are excluded from stacking.
- Cancels StackMob's `StackSpawnEvent` and `StackMergeEvent` when a SkyXPets pet is involved.
- Removes stale StackMob stack data from newly spawned pets.
- Removes already-stacked pet entities on load so the active pet respawns as a single pet.
- Added StackMob as a soft dependency and provided compile dependency.

## 1.0.7

- Let pets walk down slabs, stairs and short drops instead of teleporting immediately.
- Only teleport when the pet is trapped in solid blocks, in lava/fire, or beyond the distance limit.
- Added a Bedrock (Floodgate/Cumulus) pet menu. Java players keep the inventory GUI.
- Added compatible food lists with XP values to the pet details GUI and the Bedrock details form.
- Added Floodgate API and Cumulus compile-time dependencies.

## 1.0.6

- Restore the pet's custom name tag visibility every second.
- Rebuild the name tag if another plugin clears it.
- Fixes the missing pet name/level above the pet in `world_hub`.

## 1.0.5

- Fixed wandering when the owner is standing still. `Player#getVelocity()` includes the standing gravity value on Y (`-0.0784`), so the previous full-velocity check considered the owner always moving. The check now uses only horizontal X/Z velocity.

## 1.0.4

- Removed the forced `lookAt(owner)` call.
- Set `follow-side` and `flying-follow-side` to `0.0` by default.
- Turning the player's head no longer moves or rotates the pet.

## 1.0.3

- Added independent wandering within 4 blocks when the owner is stationary.
- Added `wander-enabled`, `wander-radius`, `wander-min-distance` and `wander-interval-seconds`.
- Ground and flying pets supported.

## 1.0.2

- Removed the behind-the-player follow offset.
- `follow-behind` and `flying-follow-behind` default to `0.0`.

## 1.0.1

- Fixed pet spawns in WorldGuard protected hub regions by clearing cancelled `CreatureSpawnEvent`s for pet spawns.
- Increased ground speed to `0.55` and flying speed to `0.60`.
- Added a warning when a pet spawn is still cancelled.
