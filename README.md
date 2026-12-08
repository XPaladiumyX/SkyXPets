# SkyXPets

Cosmetic miniature pets for SkyXNetwork.

## Features

- 9 pets: Wolf, Cat, Fox, Axolotl, Panda, Rabbit, Bee, Parrot and Allay.
- Shared MySQL/MariaDB storage for Lobby, Survival and Mining Tycoon.
- Cross-server pet data and session locks.
- Pet levels, feeding, name colors, variants and accessories.
- Java and Floodgate/Bedrock username support.
- Native Bedrock forms through Floodgate/Cumulus, plus the Java inventory menu.
- Compatible food and XP list in the pet details menu.
- Pets wander around a stationary owner, follow when the owner moves, and teleport when too far away.
- Pets can walk down slabs, stairs and short drops; unsafe teleports are limited to traps, lava/fire and the distance limit.
- Pets are excluded from StackMob stacking.
- WorldGuard protected hub support.

## Build

Requirements:

- Java 25
- Maven 3.9+

```bash
mvn -B package
```

The shaded jar is written to `target/SkyXPets-<version>.jar`.

For Paper 1.21.11, use the same build with `api-version: '1.21'` in `plugin.yml`. The code is compatible with both Paper 26.1.2 and Paper 1.21.11.

## Configuration

The plugin creates `plugins/SkyXPets/` with:

- `config.yml`
- `pets.yml`
- `menus.yml`
- `messages.yml`

Important settings:

- `database`: shared database credentials.
- `network.server-id`: unique ID for each server.
- `behavior.ground-speed` / `behavior.flying-speed`: movement speed.
- `behavior.follow-behind` / `behavior.follow-side`: follow offsets. Both can be 0.
- `behavior.wander-*`: independent wandering radius, minimum distance and interval.
- `behavior.teleport-distance`: distance at which the pet teleports to the owner.

## Commands

- `/pets` - open the pet menu.
- `/pets summon <pet>` - summon a pet.
- `/pets away` - store the active pet.
- `/petadmin give <player|uuid> <pet> [transaction]` - grant a pet.
- `/petadmin revoke <player|uuid> <pet> [transaction]` - revoke a pet.
- `/petadmin list <player|uuid>` - list owned pets.
- `/petadmin reload` - reload the configuration.

## Development note

The 1.0.x source was reconstructed from the 1.0.0 jar because the public repository initially contained no source. The 1.0.1 to 1.0.5 fixes were applied on top of that source.
