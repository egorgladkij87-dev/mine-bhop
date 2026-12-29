# BHop 1.0.19 — high-latency jump sampling fix

This version keeps the BHop movement model and speed tuning, but stops treating a client-reported position as the vertical jump velocity.

## Changes
- `PlayerJumpEvent#getTo()` is documented by Paper as client-reported and not representative of the jump arc. Its Y delta is no longer used as takeoff velocity.
- Jump takeoff now starts from the original vanilla-sized `0.42` vertical impulse, still subject to the existing jump-height limiter.
- For players above `latency-compensation.max-client-motion-ping-ms` (default 80 ms), vertical motion is integrated from server ticks instead of trusting packet-derived `PlayerMoveEvent` Y deltas.
- The bounded input/landing grace from 1.0.18 remains in place.
- Horizontal direction and initial horizontal distance sampling remain unchanged; this patch does not attempt a full movement-physics redesign.

## Build
The Gradle project targets Java 25 and Paper 26.3 build 278. Expected artifact: `build/libs/BHop-1.0.19.jar`.
