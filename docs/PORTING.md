# SPZR Bedrock-to-Java port plan

## What is in the supplied source

The uploaded `SPZR-EFX-0.2.0.0-source.zip.txt` is a ZIP archive containing SPZR 0.2.0.0. Its main runtime is C++ for Bedrock 1.26.52 on Android ARM64. Important subsystems include:

- Room geometry and material analysis (`EnvironmentProbe`, `DirectionalRoomAnalysis`, `SppRoomMeasurement`, `RoomAcousticController`).
- Per-source obstruction and low-pass/volume evaluation (`AcousticEvaluator`).
- Reverb and echo processing through a custom OpenAL Soft loopback/EFX path, with FMOD hooks and a source-occlusion path.
- Doppler pitch adjustment and launcher-specific feature toggles.

The archive also contains a snapshot of Sound Physics Remastered Java sources, but those are upstream reference code and are not the Bedrock SPZR runtime. The Java edition implementation must target Minecraft 1.20.1 and Forge 47; Bedrock's game-memory offsets, ARM64 detours, Android preloader, and FMOD ABI are not applicable.

## Port milestones

1. **Forge project foundation (started):** Forge 1.20.1 / 47.2.0 / Java 17 metadata, mod entry point, and client configuration.
2. **Portable acoustics model:** translate the SPZR material profiles, ray-based obstruction, room measurements, smoothing, and safe-value constraints into testable Java code without Minecraft dependencies.
3. **Minecraft world adapter:** sample collision shapes/material properties on the client thread and provide bounded ray queries. Never query a live `ClientLevel` from the audio thread.
4. **Sound-source integration (initial slice implemented):** Forge's non-streaming and streaming sound-start events snapshot positional sound data, defer block queries to the Minecraft client thread, and apply occlusion gain to the source channel. The engine-independent model and client-level collision-shape raycaster are connected. OpenAL EFX low-pass filters are now attached from Minecraft's serialized sound executor when the runtime advertises `AL_EXT_EFX`.
5. **Room effects:** add and verify guarded OpenAL EFX reverb/echo against Java Edition backends. Do not assume the Bedrock custom OpenAL loopback or FMOD master-DSP behavior transfers. Room-adaptive tuning and device coverage remain.
6. **Doppler, settings, and verification:** add source velocity tracking and test wall counts, apertures, open air, caves, underwater paths, menus, and world changes. Percentage controls for occlusion/reverb/echo are available through Forge's config screen.

## Current behavior

The Forge bootstrap and client configuration are in place. The standalone direct-occlusion model supports bounded multi-block ray traversal, non-full-block absorption, aperture/diffraction rays, independent sound-volume/low-pass targets, underwater filtering, and conservative handling of unavailable world queries. Client sound events are connected to a `ClientLevel` collision-shape raycaster; live logs confirm positional sound occlusion and gain changes in-game. A guarded OpenAL EFX low-pass implementation bypasses when the device lacks EFX. The v0.1.0.3 Zalith/Android test confirmed startup and live occlusion but reported that OpenSL provides no EFX support, so low-pass was bypassed there. Volume attenuation was strengthened in v0.1.0.4. Version 0.1.0.5 adds guarded EFX reverb/echo sends and percentage strengths for occlusion, reverb, and echo. Version 0.1.0.6 registers a dedicated Forge Mods-screen config page with interactive strength sliders and effect toggles; the previous build only registered the TOML config and did not supply a screen factory. The tested OpenSL backend lacks EFX, so v0.1.0.7 adds a capped software fallback using delayed, quieter copies for short one-shot sounds. Version 0.1.0.8 uses a denser, slightly pitch-diffused series of short taps for a more reverb-like tail, distinct from the longer echo repeats. This is still a tick-quantized approximation, not true convolution reverb; room-adaptive tuning and device verification remain. Unit tests cover clear paths, a solid wall, unavailable world data, underwater filtering, and material profiles.

Doppler and room-dependent reverb/echo adaptation remain outstanding. The new EFX code needs builds and device testing on an EFX-capable desktop backend before being treated as verified.
