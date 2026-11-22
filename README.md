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

This remains a staged port rather than a line-for-line conversion. Direct obstruction, EFX-guarded effects, the config screen, and PCM feedback reverb are implemented; EFX effects are bypassed when the active device does not provide EFX. The PCM fallback is a lightweight model, not convolution reverb. **RT Audio (Beta)** adds an opt-in diffuse-chord measurement that estimates room decay and feeds that estimate into future static positional PCM reverb uploads. It costs up to 32 client-world raycasts per configured measurement interval and falls back to the prior reverb tuning until a room estimate is available. The Java port still does not reproduce Bedrock's native FMOD/OpenAL Soft bridge, and Doppler and room-adaptive EFX remain outstanding. See [`docs/PORTING.md`](docs/PORTING.md) for scope and limitations.
