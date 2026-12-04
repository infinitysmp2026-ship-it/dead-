# Pixy Deadly Finisher (Fabric 1.21.11)

A cinematic, server-authoritative multiplayer "finisher" mod. Target another player, press the finisher key, and the
attacker walks up, grabs, punches, launches the target backwards in a burst of purple energy, and the target is
knocked out (non-graphic) before getting back up while the attacker turns and walks away.

* Minecraft Java 1.21.11 - Fabric Loader >= 0.18.4 - Fabric API 0.141.1+1.21.11 - Java 21 - Gradle 9.2.1 - Loom 1.14
* **Must be installed on the server and on every client** that should see the animation.
* No external animation library: all animation is custom code (`AnimationLibrary` keyframes + `FinisherAnimator`).

## Controls (rebind in Options > Controls > "Pixy Deadly Finisher")
| Action | Default |
|---|---|
| Target player (aim at someone to lock on, otherwise cycles nearest players; Sneak + key clears) | `R` |
| Execute finisher on current target | `G` |

A purple outline + bobbing marker is drawn on the target, and a HUD readout shows name, distance and the finisher key.

## Install
1. Install Fabric Loader for 1.21.11 and put Fabric API 0.141.1+1.21.11 (or newer 1.21.11 build) in `mods/`.
2. Put `pixy-deadly-finisher-1.0.0.jar` (from `build/libs/`) in `mods/` on the server **and** on each client.

## Build
```
gradle wrapper --gradle-version 9.2.1     # once, only if you want gradlew; IntelliJ doesn't need it
./gradlew build                            # jar ends up in build/libs/
./gradlew runClient                        # dev client
./gradlew runServer                        # dev server
```
### IntelliJ IDEA
`File > Open` the project folder (the `build.gradle`), choose "Open as Project", set the Gradle JVM / Project SDK to
**JDK 21**, let Gradle sync, then run the Gradle task `genSources` (optional) and use the generated
`Minecraft Client` run configuration. Test multiplayer by running `runServer` plus two clients
(`runClient` twice, second one with a different `--username` via an extra run configuration).

## Configuration - `config/pixy_finisher.json` (created on first launch)
| Option | Default | Side | Meaning |
|---|---|---|---|
| `animationDurationTicks` | 110 | server | Length of everything after the approach (60-400 ticks) |
| `cooldownSeconds` | 10 | server | Per-attacker cooldown |
| `purpleParticles` | true | server | Purple energy particles on/off |
| `particleDensity` | 1.0 | server | Particle count multiplier |
| `finisherRange` | 8 | server | Max distance when activating |
| `finisherDamage` | 0 | server | Optional non-lethal damage (never drops target below 0.5 hearts) |
| `cameraShakeIntensity` | 1.0 | client | Shake + zoom strength (0 = off) |
| `targetingRange` | 16 | client | Max targeting distance |
| `forceThirdPerson` | true | client | Third-person camera during finisher |
| `cinematicBars` | true | client | Letterbox bars |

## How it works
**Server (authoritative)** - `FinisherManager`
* Client sends only `RequestFinisherC2S(targetUuid)`. The server re-validates: both alive/not spectator/not creative target,
  same world, range, line of sight, both on ground and not riding/swimming/gliding, PvP enabled, cooldown, and that neither
  player is already in a session (duplicate activation rejected).
* The server owns the timeline and broadcasts `Start / Phase / Impact / End` packets to the two players and everybody
  tracking them. Clients never decide damage, knockback or phase changes.
* Approach times out after 5 s; sessions abort safely on disconnect, death, dimension change, spectator, vehicle etc.
* Punch = server-applied launch velocity (+ optional non-lethal damage), server-spawned particles and sounds.
* Participants cannot attack or be attacked during the cinematic.

**Client**
* The attacker's approach/walk-away uses *real* player movement (scripted input via `KeyboardInputMixin`), so vanilla
  walking animation and server movement validation stay correct; facing is smoothly steered. The target is input-frozen.
* `PlayerEntityModelMixin` blends the custom keyframed poses over vanilla poses with per-body-part weights (arms, legs,
  torso, head) so transitions have no pops; `PlayerEntityRendererMixin` tilts the target's body for flight/knockout.
* `CameraMixin` / `GameRendererMixin` add impact shake, impact zoom and subtle cinematic sway; the perspective is
  restored when the session ends (or on disconnect).

## Project layout
```
src/main/java/com/pixy/finisher
  PixyFinisher.java            common entrypoint
  config/PixyConfig.java       JSON config
  core/Phase.java              shared phase timings
  network/*                    5 payloads + registration
  server/*                     FinisherManager (logic), FinisherSession, FinisherEffects (particles/sound)
  client/*                     state, animation, camera, HUD, targeting, entrypoint
  mixin/client/*               client mixins (render-state based)
src/main/resources             fabric.mod.json, mixins json, lang, icon
```

## Known limitations
* Written against Yarn `1.21.11+build.4` APIs without access to a build environment; see the delivery notes about
  compile verification.
* The whole-body tilt rotates around the feet, so a lying player's hitbox is still the standing one.
* Players who start tracking the pair mid-session see only later phases.

## 1.21.11 notes
* Target indicator is the vanilla purple glow outline (visible through walls) + HUD readout.
* Pose is computed in `PlayerEntityRendererMixin.updateRenderState`, carried on the render state, and applied to every
  biped model (player + armor) in `BipedEntityModelMixin`.
