# BHop 1.0.20 — stable vertical movement on high latency

## Why this change
The previous builds integrated gravity in the plugin and wrote a calculated Y velocity back every server tick. With delayed client movement snapshots, this could produce uneven vertical impulses across consecutive hops (one short hop followed by a normal hop).

## Changes
- BHop now changes horizontal velocity only during normal movement.
- The current server-side Y velocity is preserved when the plugin applies its horizontal momentum, so Paper/Minecraft owns jump gravity and landing.
- Wall-slide handling also preserves the current vertical velocity.
- Explicit obstacle-step and sneaking auto-repeat impulses remain isolated special cases.
- Removed the old client-packet vertical-motion sampling and threshold; packet Y deltas are no longer used to build the jump arc.
- Kept bounded input/landing grace based on the player's reported RTT.
- Horizontal acceleration, directional turning, speed cap, and jump gain settings are unchanged.

This is a stability baseline, not a full CS2/Source physics rewrite. Expected artifact: `build/libs/BHop-1.0.20.jar`.
