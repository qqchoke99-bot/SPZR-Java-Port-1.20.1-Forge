# SPZR Java Edition port (Forge 1.20.1)

This repository is the Java Edition port target for the attached **SPZR-EFX 0.2.0.0** source. The source archive is a Bedrock Android/ARM64 native mod; it is not itself a Java mod. This project is a fresh Forge 1.20.1 implementation, not a binary conversion.

## Target

- Minecraft Java Edition 1.20.1
- Minecraft Forge 47.2.0
- Java 17
- Mod id: `spzr`

## Build

Use a Java 17 JDK and Gradle, then run `gradle build`. The ForgeGradle plugin downloads Minecraft/Forge development dependencies on the first build. The mod JAR is written to `build/libs/`; the GitHub Actions build also uploads it as the `spzr-forge-1.20.1` artifact on successful runs.

## Port status

The repository has the Forge mod bootstrap/client configuration, an engine-independent Java implementation of SPZR's direct-occlusion calculation, a client-world raycast adapter, and Forge sound-start handlers that apply obstruction gain to positional sounds. The Bedrock implementation's native hooks, FMOD bridge, OpenAL Soft loopback device, and LeviLauncher menu ABI cannot be used in Java Edition as-is.

This is an early port. Direct occlusion is confirmed working in-game, and v0.1.0.4 strengthens its volume fallback. A guarded OpenAL EFX reverb/echo prototype was added in v0.1.0.5; Zalith's OpenSL backend reported no EFX support, so these effects (and low-pass) are bypassed on that device. Version 0.1.0.6 adds an explicit Forge Mods-screen config page with strength sliders and effect toggles. Version 0.1.0.7 added a delayed-copy fallback when OpenAL EFX is unavailable. Version 0.1.0.8 makes that fallback's reverb tail denser and more diffuse, and fixes the config page's small-screen layout. This remains an approximation rather than convolution reverb. Room-adaptive effect tuning and Doppler remain outstanding. See [`docs/PORTING.md`](docs/PORTING.md) for the feature inventory and milestones.
