# Install, Upgrade and Uninstall (0.80.1 stable)

> Stale: 2026-12-26 reviewed | Entry: [README.en.md](../../README.en.md) | Flags: [FLAGS.md](../FLAGS.md)

## Download & extract
- **Console/launcher program**: extract `StarCore-Engine-v0.80.1-final.zip` to a separate directory outside the game folder; keep it as the package root for software updates.
- **Mod zip**: `StarCore-Engine-v0.80.1-mod.zip` has top-level `galaxy-kernel/`; extract into the game `mods/` or install with the installer.
- Bring your own Java 17+ (JRE/JDK); StarCore does not bundle, download or install Java.

## Install / upgrade
1. Run `GalaxyKernelCore.exe`, select the game root containing `starsector-core`.
2. Click One-click install/update; upgrades back up first and preserve existing user configuration (including `opaquePresent`, `genirBatch`, etc.).
3. Click Launch game or run `GalaxyKernelLauncher.exe`; do not run `starsector.exe` directly.
4. Optional components are downloaded from official Releases or imported as local zips only when manually selected in the component workshop; not installed by default.

## Uninstall / rollback
- Uninstall preserves user config, saves and starsector-core backups by default; `-PurgeUserConfig` clears user config explicitly.
- Compatibility fixes (frfix injection, font DDS cleanup, Miko_Rouge.bat rewrite, VIC fix) back up first and support rollback.
- JAR backups/state stay in `starsector-core/`; mismatched JAR state triggers re-patching automatically.
