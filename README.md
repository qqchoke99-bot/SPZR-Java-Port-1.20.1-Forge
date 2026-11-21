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

This is an early, unverified vertical slice: low-pass filtering, room reverb, echo, and Doppler are not yet connected to the Java sound engine, and the current changes still need a Java 17/Forge build and in-game testing. See [`docs/PORTING.md`](docs/PORTING.md) for the feature inventory and milestones.
