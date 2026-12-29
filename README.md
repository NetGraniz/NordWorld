# NordWorld

Move phantoms to the End and set a shared firework cooldown on Paper and Folia.

## Install

Remove NordPhantoms and NordFireworks first. NordWorld replaces both.

1. Download [NordWorld-1.0.1.jar](https://github.com/NetGraniz/NordWorld/releases/download/v1.0.1/NordWorld-1.0.1.jar).
2. Stop your Paper or Folia server. Put the JAR in its `plugins` folder. Remove any older NordWorld JAR.
3. Start it to create the settings files.

Supports Minecraft 26.3. Built with Java 25.

## Settings

- **Phantoms** no longer spawn in the Overworld. In the End they spawn near natural terrain and stay quiet and peaceful until attacked. In `phantoms.yml`, the default `spawn.chance` of `0.10` means a 10% chance per player every 1,200 ticks (about one minute).
- **Rockets** share one cooldown across both hands and all slots, including elytra boosts. In `fireworks.yml`, set `cooldown-ticks` to `40` for two seconds at 20 TPS or `0` to disable new cooldowns.

## Permissions

- `nordworld.admin` lets operators run `/nordworld reload`. If either file is invalid, both keep their previous settings.
- `nordworld.fireworks.bypass` skips new cooldowns. Grant it explicitly, even to operators.

## License

NordWorld is licensed under [GNU GPL v3.0 only](LICENSE).

## GitHub Actions

Pushes to `main` and manual runs build and verify the project. Download the binaries and `SHA256SUMS.txt` from the Actions run for seven days.

Increase the root `pom.xml` version (X.Y.Z) and push to `main` to publish automatically. CI compares the version with the commit before the entire push. After a successful build and checksum verification, it tags the tested commit as `vX.Y.Z` and publishes a GitHub Release.

Unchanged or lower versions and manual builds do not publish. You can still push a matching version tag manually. Existing tags and releases are never overwritten.
