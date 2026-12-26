# Troubleshooting (0.80.1 stable)

> Stale: 2026-12-26 reviewed | Entry: [README.en.md](../../README.en.md) | Flags: [FLAGS.md](../FLAGS.md) | Limits: [LIMITATIONS.md](LIMITATIONS.md)

## Vulkan B combat stutter / high CPU
- Make sure FR is present (`starsector-core/fr.jar`); in A/B, temporarily removing FR made it clearly worse — do not delete FR.
- Try `genirBatch=false` in `mods/galaxy-kernel/config/galaxy-kernel.properties` (may feel slightly smoother, not guaranteed); keep `opaquePresent=true`.
- `opaquePresent=false` is for diagnostics only and makes launcher/UI transparent again; restore `true` afterwards.
- If still unsatisfied, switch back to GL rendering mode. Vulkan B is experimental; the remaining slight stutter is most likely Zink translation overhead.

## Launcher/UI transparent
- Ensure you launch through the StarCore launcher (Vulkan B staging Mesa DLLs) and `opaquePresent=true`; check `starsector-core/galaxy-agent.log` for `OPAQUE_PRESENT switch=true transformer=REGISTERED`; if it logs `OPAQUE_PRESENT disabled reason=...`, report that line.

## Game fails to start / crashes
- Launch through `GalaxyKernelCore.exe` or `GalaxyKernelLauncher.exe`, not `starsector.exe` or old `Miko_Rouge.bat`.
- Use launcher safe mode (`--safe-mode` or `safeMode=true`) to disable probes/batching/aggressive parallel when isolating issues.
- Check `starsector-core/galaxy-agent.log`, `starsector.log`, `aggressive-errors.log` and `galaxy-launcher.log`.

## Components & Java
- Bring your own Java 17+; below 17 blocks launch.
- FR / Hypernova / VramOptimizer are optional; VramOptimizer DDS/BC7 still requires external `DDSCreator.exe`.
- Compatibility fixes back up first and can roll back; do not delete `starsector-core/*.bak-galaxykernel-*` backups.
