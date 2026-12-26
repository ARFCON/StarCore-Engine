<p align="right"><a href="INDEX.md">简体中文</a> | <a href="INDEX.en.md">English</a></p>

# 星核引擎 · 单一源索引

> Stale: 2026-12-26 已复核
> 当前状态：**0.80.4 修复版**（2026-12-26，已发布 GitHub Release `v0.80.4`（id `498519634`，https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.4）并部署 D/A；修复 0.80.3 的 Refit 面板闪退）；构建 exit 0、`MAIN_COMPILE_OK sources=239`、`TESTS passed=321 failed=0`、`TEST_COMPILE 100`、agent 891271 B、combined 1845598 B；C# 18 夹具 334/0（`UiMotionTests` 71/0、`compileWarnings=0`）；FastVerify 65.32s（PS5.1 500/0 + pwsh7 500/0）；D live 探针 `CampaignRefitObserver`/`CampaignProductionObserver`/`HypernovaCombatPlugin`=true、niko 6/6=true、`qolp_clock`/`BUtil_CampaignEFS`=true、`No101_VoyagerDerelictFleetManager`=false、`No101_DerelictFleetManager`=true；实际策略覆盖 848 脚本：771 main / 77 parallel（0.80.3 为 479/369；新增 main 292 = direct/hierarchy 223 + helper-only 69；helper 扫描是主要保守代价；长跑/帧耗实机未证）。D/A live 已升级为 0.80.4（2026-12-26 22:46 部署完成，stamp 20261226-224646-f92681）；未启动游戏，用户 0.80.4 完整发布包实机复测待完成。0.80.3 为上一正式版（2026-12-26 已发布并部署 D/A，历史）；0.80.3 完整包实机未单独宣称通过（打开 Refit 面板闪退由 0.80.4 修复），长跑/多屏/帧耗未证。
> 最终包大小/SHA256 见 GitHub Release 资产与仓库 `SHA256SUMS.txt`；0.80.4 两资产为 `StarCore-Engine-v0.80.4-final.zip`（5,163,036B）与 `StarCore-Engine-v0.80.4-mod.zip`（1,794,803B）；0.80.3 两资产 final 5,150,615B / mod 1,792,145B 保留为历史（0.80.2 更早）。

## 先看这里
- 用户入口：[README.md](README.md) ｜ [English](README.en.md)
- 文档总目录：[docs/README.md](docs/README.md) ｜ [English docs](docs/README.en.md)
- 下载：GitHub Release `v0.80.4`（`final.zip` 5,163,036B + `-mod.zip` 1,794,803B，不包含 Java 或组件包；SHA256 见 Release 与 `SHA256SUMS.txt`）
- 自研 Vulkan B 署名与借鉴要求：[docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)

## 0.80.4 修复版（当前）
- 主要变化与完整说明：[README.md](README.md)（Refit 闪退根因/修复、UI/Input API 与同代码源 helper 预分类、并行覆盖 771 main / 77 parallel、保留 0.80.3 的 Vulkan 二次根因/repatch 铁律、动效 D62-23、niko_MPC CME 修复（6/6）、EntityLookup 并发加固与 0.80.2 能力）。
- 用户文档：[QUICKSTART](docs/QUICKSTART.md) ｜ [INSTALL](docs/INSTALL.md) ｜ [FAQ](docs/FAQ.md) ｜ [TROUBLESHOOTING](docs/TROUBLESHOOTING.md)
- English: [Quick Start](docs/en/QUICKSTART.md) ｜ [Install](docs/en/INSTALL.md) ｜ [FAQ](docs/en/FAQ.md) ｜ [Troubleshooting](docs/en/TROUBLESHOOTING.md)
- 验证与边界：[TESTING.md](docs/TESTING.md) ｜ [LIMITATIONS.md](docs/LIMITATIONS.md) ｜ [UNFINISHED-0.70.1.md](docs/archive/UNFINISHED-0.70.1.md)（历史缺口清单）
- 0.80.4 本地验证：构建 exit 0、`MAIN_COMPILE_OK sources=239`、`TESTS passed=321 failed=0`、`TEST_COMPILE 100`、agent 891271 B、combined 1845598 B；C# 18 夹具 334/0（`UiMotionTests` 71/0、warnings=0）；D live 探针 `CampaignRefitObserver`/`CampaignProductionObserver`/`HypernovaCombatPlugin`=true、niko 基类+5 个具体子类 6/6=true、`qolp_clock=true`、`BUtil_CampaignEFS=true`、`No101_VoyagerDerelictFleetManager=false`、`No101_DerelictFleetManager=true`；并行覆盖 848 脚本：771 main / 77 parallel（0.80.3 为 479/369；新增 main 292 = direct/hierarchy 223 + helper-only 69；helper 扫描是主要保守代价；长跑/帧耗实机未证）；FastVerify 已通过（PS5.1 500/0 + pwsh7 500/0，65.32s）；0.80.4 已发布 GitHub Release `v0.80.4`（id 498519634）并部署 D/A；资产与 SHA256 见 `SHA256SUMS.txt`。详见 [TESTING.md](docs/TESTING.md) §2。
- 实机与残余：0.80.4 修复 Refit 闪退并完成本地构建/测试/独立只读复核（编译后 TestMain 321 PASS/0 FAIL 含新用例；策略探针 848/771/77 与 D 目标类一致）；**D/A live 已升级为 0.80.4（2026-12-26 22:46 部署完成，stamp 20261226-224646-f92681）；未启动游戏，用户 0.80.4 完整发布包实机复测待完成**；0.80.3 历史（2026-12-26 21:37-21:39 短时实机：Vulkan `applied/mesa-zink-verified`、`ZINK_GL_CAPTURE thread=Thread-2-FR-Render`、无 `configure failed`）为 0.80.3 修复前序热修证据；0.80.3 完整包实机未单独宣称通过。**残余**：Refit 修复后长跑、同轮其它并行风险（`UW_MarketRiggerScript` NPE、`PortsideBarData` CME 等单脚本隔离兜底）、长跑/帧耗、多屏/DPI、92 Mod/旧存档/战斗长跑、其它脚本/间接引用长期隔离、RuntimeReport/启动参数、GPU 基准、网络/安装器 GUI 未证。
- Vulkan B 仍为实验方案（长跑/多屏动效未证）；0.80.2 的透明与战斗性能 A/B 结论保留：关 `opaquePresent` 无差异、关 `genirBatch` 主观略顺（未证明）、临时移除 `fr.jar` 明显更卡 → 保留 FR、守卫与默认优化。

## 0.80.3 正式版（历史）
- 0.80.3 已发布 GitHub Release `v0.80.3`（id=498475190，2026-12-26）并部署 D/A（备份后 repatch；D live 探针 niko 6/6=true、`qolp_clock`/`BUtil_CampaignEFS`=true、`No101_VoyagerDerelictFleetManager=false`、`No101_DerelictFleetManager=true`；配置 62 true/六项并行 true/`safeMode=false`；`render-backend` restart-required）；两资产 final 5,150,615B / mod 1,792,145B、打包 84/84 PASS、公开同步 files=677 / members=0 / work=0 / localpaths=0 / deps=12/12；0.80.3 并行覆盖 369/848=43.5%，保守安全排除、无纯普通误伤；0.80.3 的 Refit 面板闪退由 0.80.4 修复。0.80.2 为更早正式版历史。

## 文档与配置
- 变更：[CHANGELOG.md](docs/CHANGELOG.md) ｜ [CHANGELOG-HUMAN.md](docs/CHANGELOG-HUMAN.md)
- 限制/开关/配置：[LIMITATIONS.md](docs/LIMITATIONS.md) ｜ [FLAGS.md](docs/FLAGS.md) ｜ [GAME-CONFIG.md](docs/GAME-CONFIG.md)
- 兼容/组件/合规/署名：[BAKING.md](docs/BAKING.md) ｜ [MOD-PACKAGING.md](docs/MOD-PACKAGING.md) ｜ [COMPLIANCE.md](docs/COMPLIANCE.md) ｜ [0.70.1-LICENSE-INVENTORY.md](docs/0.70.1-LICENSE-INVENTORY.md) ｜ [VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)
- 接口与实现：[MOD-COMPAT-API.md](docs/MOD-COMPAT-API.md) ｜ [IMPLEMENTATION-INDEX.md](docs/IMPLEMENTATION-INDEX.md) ｜ [MEMORY-INDEX.md](docs/MEMORY-INDEX.md)
- 0.70.1 基线（历史参照）：[UNFINISHED-0.70.1.md](docs/archive/UNFINISHED-0.70.1.md) 等保留；0.70.1 历史验证数字见 README 与 TESTING。

## 支持与许可
- 捐献（自愿，不影响功能）：[支付宝/微信赞赏码](README.md#支持与捐献)；两张图位于 `docs/assets/`：`donate-alipay.jpg`、`donate-wechat.png`。
- 星核自有代码 MIT；**自研 Vulkan B 模块署名 StarCore Engine / ARFCON（ARFCON/StarCore-Engine），借鉴/复制/改写/再分发须保留署名与来源链接并遵守 MIT**，详见 [VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md) 与 [README.md](README.md#许可与声明)。
- 非 Fractal Softworks 官方；第三方许可与边界见 [COMPLIANCE.md](docs/COMPLIANCE.md) 与 [README.md](README.md#许可与声明)。
