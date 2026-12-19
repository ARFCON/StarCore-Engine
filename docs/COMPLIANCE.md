# 合规与分发边界

> Stale: 2026-12-19 已复核

## 本地工具与游戏文件

- `galaxy-converter` 只处理用户自己合法持有的游戏副本，不包含游戏 JAR、游戏原版类文件或反编译源码。
- 交付包不包含 `starfarer_obf.jar`、`starfarer.api.jar` 或其他游戏本体/修改后的完整游戏 JAR。
- 本地反编译参考（`reference/`）、上游 agent 原件与 live 验证证据不进入公开分发包；它们在分析工作区本地保留。
- 公开分发转换器、补丁脚本或包含游戏字节码的产物前，必须取得 Fractal Softworks 的许可；本包当前仅用于本地验证。

## 第三方组件

- Starsector Combat Turbo v0.9.3：MIT License，作者 yaoshi / Starsector Combat Turbo Contributors；保留 `mod/galaxy-kernel/LICENSE-COMBAT-TURBO-MIT.txt`、上游 README/CHANGELOG 与署名。
- agent 内嵌重定位 OW2 ASM：BSD 3-Clause；由 9.7.1 升级到 9.11.1 以支持 JDK28 class file major 72；保留 `THIRD-PARTY-ASM.txt`；上游原件保存在本地 reference，不随包分发。
- SSOptimizer（KasumiNova，MIT License）：仅借鉴并改写 CollisionGrid BVH（`perf/galaxy/combat/CollisionGridBvh*`）与 ASM 接入设计；保留 `mod/galaxy-kernel/LICENSE-SSOPTIMIZER-MIT.txt`、`docs/LICENSE-SSOPTIMIZER-MIT.txt`；未复制其原生 DLL、RFB/LWJGL 运行时、字体/IME 或独立 Launcher。
- 上游原始 JAR 仅作 `vendor/` 构建输入（不进入公开包）；其 `io.combatturbo.mod.*` 与 `io.combatturbo.agent.*` 类已合并进 Galaxy Kernel 自有 `jars/galaxy-kernel-mod.jar` 与 `agent/galaxy-kernel-agent.jar`；上游 agent 的 ASM 替换与类合并均在包内许可下进行。
- 统一 agent 入口 `perf.galaxy.agent.GalaxyCombinedAgent` 先调用上游 `AgentMain.premain` 再调用我们的 `GalaxyAgent.premain`；`mod_info.json`、前端插件与安装脚本为本项目代码。
- `galaxy_kernel` Mod 使用上游 MIT 许可以及本项目自己的补丁/前端；上游作者与贡献者署名不得移除。

## 运行时与用户设置

- 转换器与运行时 helper 默认开启（`profile=all`）；`safe`/`aggressive` 保留用于回滚或对照。
- 旧存档兼容已按用户确认放弃；需要新存档/重新开局验证；不承诺跨版本存档迁移。
- 不改用户画面/显卡设置；Combat Turbo 的实验性渲染合批等可选开关保持默认关闭。
- MOD/脚本/GL 保持主线程；商品并行仅白名单精确 CommodityOnMarket，未知子类/小列表自动串行。
- 不修改第三方 Mod 的类或 JAR（我们的转换器只改游戏本体 JAR；上游 agent 按自身白名单处理游戏类）。

## 已知限制

- 最终验证完成了启动与新战役加载、worker 线程和 helper 类加载、状态行与错误日志检查；未完成受控 A/B、p95/p99、长时压力与全 MOD 逐项回归。
- 商品 eMod 缓存与星系 60 槽调度的语义/收益仍需进一步游戏内测量；缓存假设见 [OPTIMIZATIONS.md](OPTIMIZATIONS.md)。
- Combat Turbo 可选实验/诊断项默认关闭；`tesselator-bounds-cache` 因 incoming transformation drift 自动跳过。
- 公开分发前重新核对 Fractal 许可与第三方许可证；游戏版本更新后需重新验证类形状和补丁。
