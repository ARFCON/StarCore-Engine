<p align="right"><a href="INDEX.md">简体中文</a> | <a href="INDEX.en.md">English</a></p>

# 星核引擎 · 单一源索引

> Stale: 2026-12-25 已复核
> 当前状态：`main` 开发版 **0.71.0（占位）**；**0.71 开发版已实现并通过本地离线/场景验收**；**GitHub Release 未发布**，最新正式版仍为 **v0.70.1**；真机/用户环境/真实网络未全证；不自动发布 Release、不自动部署。
> 最终包大小/SHA256 以 GitHub Release 资产与仓库 `SHA256SUMS.txt` 为准，本页不写死。

## 先看这里
- 用户入口：[README.md](README.md) ｜ [English](README.en.md)
- 文档总目录：[docs/README.md](docs/README.md) ｜ [English docs](docs/README.en.md)
- 下载：[GitHub Release v0.70.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.70.1)（0.71 开发版 Release 未发布，无下载链接）

## 0.71 开发版（已实现并通过本地离线/场景验收；Release 未发布）
- 已实现内容与验证边界：[README.md](README.md)（Java 自动检测/切换、主页整合、FleetCounts 回退、VO 版本匹配、Moci RenderGuard、卸载 S10）。
- 用户文档：[QUICKSTART](docs/QUICKSTART.md) ｜ [INSTALL](docs/INSTALL.md) ｜ [FAQ](docs/FAQ.md) ｜ [TROUBLESHOOTING](docs/TROUBLESHOOTING.md)
- English: [Quick Start](docs/en/QUICKSTART.md) ｜ [Install](docs/en/INSTALL.md) ｜ [FAQ](docs/en/FAQ.md) ｜ [Troubleshooting](docs/en/TROUBLESHOOTING.md)
- 0.71 开发版已实现并通过本地离线/场景验收；Release 未发布、最新正式版 v0.70.1；真机/用户环境/真实网络未全证；未证项与边界以 [LIMITATIONS](docs/LIMITATIONS.md)、[TROUBLESHOOTING](docs/TROUBLESHOOTING.md) 和各 Release 说明为准。
- 0.71 开发版最新本地验证：最终全量构建（JDK17）exit 0、`MAIN sources=170`/`API=17`/`test sources=77`、`TESTS 218/0`、`AGENT`/`CORE`/`LAUNCHER` OK、`AGENT_*SMOKE_OK`、`PATCH_DUMP_OK`；C# 夹具 8/74/0；`Test-GalaxyEnv -SkipPwsh 431/0`；`FastVerify ps51 434/0 + pwsh7 434/0 = 868/0`；UI verify 19/19；VO Resolve 3/3（真实网络，限额余 36）；Moci guard 离线 TestMain 218/0 含 2 新测；详见 [TESTING.md](docs/TESTING.md) §1。

## 0.70.1 当前正式版（已发布）
- 变更：[CHANGELOG.md](docs/CHANGELOG.md) ｜ [CHANGELOG-HUMAN.md](docs/CHANGELOG-HUMAN.md)
- 验证与缺口：[TESTING.md](docs/TESTING.md) ｜ [UNFINISHED-0.70.1.md](docs/UNFINISHED-0.70.1.md)
- 限制/开关/配置：[LIMITATIONS.md](docs/LIMITATIONS.md) ｜ [FLAGS.md](docs/FLAGS.md) ｜ [GAME-CONFIG.md](docs/GAME-CONFIG.md)
- 兼容/组件/合规：[BAKING.md](docs/BAKING.md) ｜ [MOD-PACKAGING.md](docs/MOD-PACKAGING.md) ｜ [COMPLIANCE.md](docs/COMPLIANCE.md) ｜ [0.70.1-LICENSE-INVENTORY.md](docs/0.70.1-LICENSE-INVENTORY.md)
- 接口与实现：[MOD-COMPAT-API.md](docs/MOD-COMPAT-API.md) ｜ [IMPLEMENTATION-INDEX.md](docs/IMPLEMENTATION-INDEX.md) ｜ [MEMORY-INDEX.md](docs/MEMORY-INDEX.md)
- 0.70.1 已发布验证数字：`TESTS passed=226 failed=0`、`TEST_COMPILE_OK sources=77`、Test-GalaxyEnv `374/0`、FastVerify `ps51 374/0 + pwsh7 374/0`（合计 `748/0`）、安装/启动器/卸载场景 `15/15`；完整实机/存档/战斗/真实组件下载仍未验，详见 `TESTING.md` 与 `UNFINISHED-0.70.1.md`。

## 支持与许可
- 捐献（自愿，不影响功能）：[支付宝/微信赞赏码](README.md#支持与捐献)；两张图位于 `docs/assets/`。
- 星核自有代码 MIT；非 Fractal Softworks 官方；许可与第三方边界见 [COMPLIANCE.md](docs/COMPLIANCE.md) 与 [README.md](README.md#许可与声明)。

