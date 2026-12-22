# SPZR Bedrock-to-Java port plan

## What is in the supplied source

The original `SPZR-EFX-0.2.0.0-source.zip.txt` contains the Bedrock Android/ARM64 native runtime. The newly supplied `SPZR-EFX-0.2.0.0-mc26.70-experimental-source.zip.txt` updates that Bedrock code for an experimental 26.70 target (and retains a separate 26.60/26.62 edition); it is not a Java/Forge update and is explicitly not verified in-game. This port remains Java Edition 1.20.1 / Forge 47.2.0. Its native hooks, Bedrock memory layouts, FMOD ABI and launcher APIs are not compatible with Java Edition. Portable acoustics math/material knowledge can be adapted, but platform code must be implemented against Minecraft/Forge APIs. The new archive's relevant portable additions include diffuse room measurement, bounded/adaptive ray work, material updates, and ISO-based air absorption. Its RT source and other advanced features remain subject to device verification in Bedrock.

The original source's main runtime is C++ for Bedrock on Android ARM64. Important subsystems include:

- Room geometry and material analysis (`EnvironmentProbe`, `DirectionalRoomAnalysis`, `SppRoomMeasurement`, `RoomAcousticController`).
- Per-source obstruction and low-pass/volume evaluation (`AcousticEvaluator`).
- Reverb and echo processing through a custom OpenAL Soft loopback/EFX path, with FMOD hooks and a source-occlusion path.
- Doppler pitch adjustment and launcher-specific feature toggles.

The archive also contains a snapshot of Sound Physics Remastered Java sources, but those are upstream reference code and are not the Bedrock SPZR runtime. The Java edition implementation must target Minecraft 1.20.1 and Forge 47; Bedrock's game-memory offsets, ARM64 detours, Android preloader, and FMOD ABI are not applicable.

## Port milestones

1. **Forge project foundation (started):** Forge 1.20.1 / 47.2.0 / Java 17 metadata, mod entry point, and client configuration.
2. **Portable acoustics model:** translate the SPZR material profiles, ray-based obstruction, room measurements, smoothing, and safe-value constraints into testable Java code without Minecraft dependencies.
3. **Minecraft world adapter:** sample collision shapes/material properties on the client thread and provide bounded ray queries. Never query a live `ClientLevel` from the audio thread.
4. **Sound-source integration (partial):** Forge's non-streaming and streaming sound-start events snapshot positional sound data, defer block queries to the Minecraft client thread, and apply occlusion gain to the source channel. The engine-independent model and client-level collision-shape raycaster are connected. OpenAL EFX low-pass filters are attached from Minecraft's serialized sound executor when the runtime advertises `AL_EXT_EFX`.
5. **Room effects (partial):** guarded OpenAL EFX reverb/echo and a PCM feedback reverb fallback are implemented. The Java port does not reproduce the Bedrock custom OpenAL loopback or FMOD master-DSP bridge. RT Audio (Beta) measures diffuse chord lengths client-side and uses measured RT60 for software PCM reverb; room-adaptive EFX tuning and device coverage remain.
6. **Remaining integration and verification:** Doppler source-velocity tracking, dynamic updates of active sounds, streamed-sound room processing, and broader device/world testing remain. Occlusion/reverb/echo strengths and the RT Audio beta toggle are available in the Forge config screen.

## Current behavior

The Forge bootstrap and client configuration are in place. The standalone direct-occlusion model supports bounded multi-block ray traversal, non-full-block absorption, endpoint-aperture rays, independent sound-volume/low-pass targets, underwater filtering, and conservative handling of unavailable world queries. The Minecraft adapter clips against collision VoxelShapes and now advances past the full ignored endpoint block instead of retrying from a tiny epsilon inside that shape. Client sound events are connected to the adapter; the user has confirmed live positional occlusion and the PCM reverb in-game. OpenAL EFX low-pass/reverb/echo bypass when the device lacks EFX (the user's OpenSL backend did not provide EFX).

Software reverb is a Schroeder-style PCM feedback network for supported 16-bit static positional buffers; it is not convolution reverb, and streamed/unsupported formats are skipped. RT Audio (Beta) is opt-in: after a 40-tick world-entry settling period, it samples up to 4 diffuse paths with 3 bounces per `environmentUpdateTicks` interval (at most 12 world raycasts per batch), computes a bounded Sabine RT60 estimate from mean chord length and estimated absorption, and uses it to alter the software reverb feedback response. The measurement resets when the dimension changes or the listener moves three blocks; before the first valid estimate it uses the standard PCM tuning. The beta also uses an ISO 9613-1 air-absorption estimate to darken distant positional sounds through the existing low-pass path; it respects the low-pass toggle and therefore remains unavailable on backends without EFX. The PCM hook keeps a weak reference to each sound buffer's dry samples and reprocesses from dry data on each channel attachment, so the feedback tuning can follow later room measurements without stacking reverb onto already-wet samples. The toggle is exposed in the Forge config screen and is off by default. Room-adaptive EFX, Doppler, dynamic updates of active sounds, broader materials calibration, and device/world verification remain outstanding.
