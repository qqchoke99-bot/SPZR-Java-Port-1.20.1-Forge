# SPZR Java Edition port (Forge 1.20.1)

This repository is the Java Edition port target for the supplied **SPZR-EFX 0.2.0.0** source snapshots, including the newer 26.70 Experimental Bedrock snapshot. Those archives are Bedrock Android/ARM64 native mods, not Java mods. This project is a Forge 1.20.1 implementation that adapts portable behavior; it is not a binary conversion.

## Target

- Minecraft Java Edition 1.20.1
- Minecraft Forge 47.2.0
- Java 17
- Mod id: `spzr`

## Build

Use a Java 17 JDK and Gradle, then run `gradle build`. The ForgeGradle plugin downloads Minecraft/Forge development dependencies on the first build. The mod JAR is written to `build/libs/`; the GitHub Actions build also uploads it as the `spzr-forge-1.20.1` artifact on successful runs.

## Port status

The repository has the Forge mod bootstrap/client configuration, an engine-independent Java implementation of SPZR's direct-occlusion calculation, a client-world raycast adapter, and Forge sound-start handlers that apply obstruction gain to positional sounds. The Bedrock implementation's native hooks, FMOD bridge, OpenAL Soft loopback device, and LeviLauncher menu ABI cannot be used in Java Edition as-is.

This remains a staged port rather than a line-for-line conversion. Direct obstruction, EFX-guarded effects, the config screen, and PCM feedback reverb are implemented; EFX effects are bypassed when the active device does not provide EFX. The PCM fallback is a lightweight model, not convolution reverb. **RT Audio (Beta)** adds an opt-in diffuse-chord room measurement that estimates decay for software PCM reverb and distance-based air absorption for low-pass filtering on EFX-capable devices. It uses up to 12 client-world raycasts per configured measurement interval and waits briefly after world entry before sampling. The Java port still does not reproduce Bedrock's native FMOD/OpenAL Soft bridge, and Doppler and room-adaptive EFX remain outstanding. See [`docs/PORTING.md`](docs/PORTING.md) for scope and limitations.

The newly supplied archive targets **Bedrock 26.70 Experimental** (with a separate 26.60/26.62 edition); those are not Java Edition or Forge versions, and their native hooks/ABI cannot be loaded by this mod. This repository remains targeted to **Java Edition 1.20.1 + Forge 47.2.0**. The port adapts portable acoustic improvements from the archive rather than copying Bedrock-specific binary hooks.
