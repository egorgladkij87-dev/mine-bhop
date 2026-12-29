# BHop 1.0.17 — latency adaptation

This patch is based on the original BHop 1.0.16 source. It intentionally does not change the movement/vertical-physics formulas.

## Changes

- A single `PlayerInputEvent` snapshot without the jump key no longer immediately destroys the active BHop state. The state gets a short, bounded grace period calculated from the player's reported RTT ping.
- The landing continuation window gets the same bounded ping-based extension. At 120 ms RTT, the extension is 2 server ticks; at 300 ms, 3 ticks.
- Compensation is enabled by default and capped at 6 extra ticks.
- `latency-compensation.enabled` and `latency-compensation.max-extra-ticks` can be adjusted in `config.yml`.
- The original speed, acceleration, jump-height, gravity, and air-strafe calculations are unchanged.

## Installation

Copy/merge the contents of this source archive into the existing plugin repository, overwriting matching files. Keep the repository's existing Gradle files and GitHub Actions workflow. Build with the repository's normal Gradle workflow; the plugin metadata version is `1.0.17`.

After installing the JAR, restart the test server and compare behavior at 120 ms ping. This is a bounded network-timing adjustment, not a guarantee that every lag spike or packet delay can be hidden.
