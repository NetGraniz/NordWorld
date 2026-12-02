# NordWorld

NordWorld combines the server's phantom behavior and firework cooldown into one Paper 26.2 / Folia 26.2 plugin. One Java 25 JAR supports both platforms.

## Features

- Prevents phantom spawning in the Overworld.
- Spawns passive phantoms over natural End terrain and away from player bases.
- Makes End phantoms aggressive and audible only after a player attacks them.
- Avoids chorus plants and redirects phantoms that become stuck.
- Applies a shared vanilla cooldown to player-launched firework rockets and elytra boosts.

## Installation

Stop the server, remove `NordFireworks` and `NordPhantoms`, and install `NordWorld-1.0.0.jar` in `plugins`. On first startup the plugin creates:

- `plugins/NordWorld/fireworks.yml`
- `plugins/NordWorld/phantoms.yml`

Do not run NordWorld together with either replaced plugin.

## Configuration reload

Edit either configuration file and run:

```text
/nordworld reload
```

Both files are loaded and validated before any live setting changes. If either file is invalid, all previous settings remain active.

## Permissions

| Permission | Allows | Default |
| --- | --- | --- |
| `nordworld.admin` | `/nordworld reload` | Operators |
| `nordworld.fireworks.bypass` | Use rockets without a new NordWorld cooldown | Nobody, including operators |

## Build

Use Maven 3.9+ and JDK 25:

```text
mvn -B -ntp clean verify
```

The output is `target/NordWorld-1.0.0.jar`.

## License

NordWorld is licensed under [GNU GPL v3.0 only](LICENSE).
