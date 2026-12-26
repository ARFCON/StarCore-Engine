# Frequently Asked Questions (0.80.1 stable)

> Stale: 2026-12-26 reviewed | Entry: [README.en.md](../../README.en.md) | Limits: [LIMITATIONS.md](LIMITATIONS.md)

**Q1: What is the latest version?**
- Latest stable is **v0.80.1**; download `StarCore-Engine-v0.80.1-final.zip` / `-mod.zip` from [GitHub Release v0.80.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.1). v0.70.1 is historical.

**Q2: Vulkan B combat feels slightly stuttery — is it the opacity guard or FR?**
- A/B results: turning `opaquePresent` off made no difference; `genirBatch=false` was similar/slightly smoother (not proven); temporarily removing FR was **clearly worse**. Keep FR and the guard; the remaining slight stutter is most likely Zink GL→Vulkan translation/pipeline overhead. Vulkan B remains experimental; GL mode or adjusting `genirBatch` are options.

**Q3: Why was Vulkan B launcher/UI semi-transparent before?**
- Zink hands backbuffer alpha to DWM composition; `OpaqueSwapGuard` clears alpha to 1.0 before each swap (RGB preserved) and only registers for Zink launches. Setting `opaquePresent=false` restores transparency (diagnostics only).

**Q4: May I borrow the self-developed Vulkan B module?**
- You are welcome to study it; **if you borrow, reference, copy, adapt or redistribute it, keep the attribution "StarCore Engine / ARFCON", link https://github.com/ARFCON/StarCore-Engine and comply with MIT**; see [VULKAN-ATTRIBUTION.md](../VULKAN-ATTRIBUTION.md).

**Q5: Do I need to install Java/components?**
- Bring your own Java 17+; FR / Hypernova / VramOptimizer are optional, unchecked by default and not bundled; install only via component workshop download or local zip import.

**Q6: Why not launch `starsector.exe` or old `Miko_Rouge.bat`?**
- They do not load StarCore agents, `--add-opens`, memory args or the converted live JAR; launch through `GalaxyKernelCore.exe` or `GalaxyKernelLauncher.exe`.
