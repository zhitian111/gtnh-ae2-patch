# GTNH AE2 Patch · v7

[English guide](README.en.md) · [构建脚本](build.py) · [离线测试](tests/) · [许可证](LICENSE)

这个实验性服务端补丁用于 **GT New Horizons 2.8.4**。它针对自动补货反复扫描大型 ME 网络库存造成的长刻，也可加速部分查不到物品的精确查询。它不重排存储盘，不改变 GT 多方块结构检查，也不保证达到特定 TPS。

仅适配 Minecraft 1.7.10 的 **AE2 rv3-beta-695-GTNH**。流体与二合一接口路径按 **AE2FC 1.4.120-gtnh** 验证。默认检查模式仍会执行模拟提取，并产生额外日志。请先在存档副本上验证。

## v7 · 无线合成终端与置顶刷新

[构建、开关和回滚](v7/README.md) · [v7 源码](v7/Upgrade.java)

限频现在覆盖 AE2FC 公共物品监视器，包括无线合成、普通和增广流体样板终端。后台更新每 8 tick 合并处理，能识别来源的当前玩家存取优先刷新。置顶状态稳定时减少全量同步。连续 400 个后台变化刻的离线测试中，无线合成窗口读列表次数从 400 降至 50。实际 MSPT 收益需在自己的网络上测量。

**从 v6 升级只需更换服务端 AE2FC。** 首次构建先按下方 v6 小节生成三个包，保留其中的 AE2 和 GregTech，再从仓库根目录执行以下命令。安装最后一行打印的 AE2FC 文件，替代 v6 的 AE2FC。每个模组只保留一个版本。客户端保持原版。

```bash
bash v7/build.sh
```

## v6 · AE2、GregTech 与 AE2FC

[v6 说明、开关和回滚](v6/README.md) · [离线测试](v6/tests/)

本版优化 AE2 库存通知、GT 的 ME 物品输入总线、空闲多方块检查和覆盖板遍历，并复用 AE2FC 流体接口单次传输中的监视器。仅适用于 GTNH 2.8.4，GregTech 5.09.51.482。原有 v4、v5 构建脚本生成中间文件，安装时只使用 v6/build/candidate 中的三个同名替换包。客户端保持原版。

从干净的源码目录构建，准备 Bash、Python 3.10+、JDK 25 和 Java 17。下方示例使用 Linux PrismLauncher 布局，按需修改 P、M 和 JAVA17。停服备份后再替换，先在存档副本验证。

```bash
export P="$HOME/.local/share/PrismLauncher"
export M="$P/instances/GT_New_Horizons_2.8.4_Java_17-25/.minecraft/mods"
export JAVA17=/usr/lib/jvm/java-17-openjdk/bin/java
export PATH="$P/java/java-runtime-epsilon/bin:$PATH"
python3 build.py --jdk "$P/java/java-runtime-epsilon" --mods "$M" --libraries "$P/libraries" --test
bash terminal/check.sh "$M/ae2fc-1.4.120-gtnh.jar" build
bash v6/candidate.sh
```

## v5 新增 AE2FC 流体样板终端优化

v5 是仓库版本。AE2 生成器及产物仍与 [v4](https://github.com/zhitian111/gtnh-ae2-patch/tree/v4) 一致。新增的 [AE2FC 服务端补丁](terminal/README.md) 单独构建。已使用 AE2 v4 的服务器只需替换 AE2FC，客户端保留整合包原版。

普通和增广流体样板终端会在下一次容器更新优先同步当前玩家存取的物品。后台库存变化默认每 8 tick 合并刷新，20 TPS 时约 0.4 秒。同一发包周期内重复更新同一种物品时保留最新数量。实际取物、编码和扣料仍走原有逻辑。持续操作时可能恢复到每刻刷新。

在仓库根目录使用 JDK 25、Python 3 和 Bash 执行以下命令。输入必须是原版 AE2FC，输出目录必须尚不存在。下方的 `build.py` 只构建 AE2。

```sh
bash terminal/check.sh "/path/to/mods/ae2fc-1.4.120-gtnh.jar" build-next
```

产物位于 `terminal/build-next/ae2fc-1.4.120-gtnh.jar`。先备份并停服，保持同一模组只有一个 JAR。用 `-Dgtnh284.ae2fc.disableThrottle=true` 重启可停用终端限频和缓冲修正，完整撤销需恢复原版 AE2FC。详见[测试范围和部署步骤](terminal/README.md)。

## v4 的供能优化

使用中子能源元件等无限供能设备时，只要 AE 网格报告 `getHasInfiniteStore() == true`，控制器向外部供电设备报告的需求就为零，省去这次网络需求遍历。普通供电仍走原有逻辑。每次查询都会重新检查标记，移除元件或切换网络后无需重启。这项改动只影响 `TileController.getFunnelPowerDemand(double)`，其他 AE 能耗计算照常运行。

**供能优化始终开启**，包括库存检查模式和 `-Dgtnh284.ae2=off`。如果外部供电表现异常，请停服恢复原版，或从 [v3](https://github.com/zhitian111/gtnh-ae2-patch/tree/v3) 重新构建旧版。v4 已包含 v3 的全部功能，直接使用原版 695 作为输入，无需先生成 v3。

离线测试使用实际控制器方法，覆盖普通供电、连续 10,001 次无限供能查询、移除无限供能、网格不可访问和切换网格。部署时建议在副本中核对外部供电设备在接入和移除无限供能后的行为。

## 从本地整合包构建 AE2

需要 Python 3.10+、完整 JDK 25 和已经安装的 GTNH 2.8.4。以下为 Linux / PrismLauncher 示例。将三个路径替换为本机路径，`--jdk` 指向含有 `bin` 的目录。无需下载依赖或启动 Minecraft。

```sh
python3 build.py --jdk "/path/to/jdk-25" \
  --mods "/path/to/instance/.minecraft/mods" \
  --libraries "/path/to/PrismLauncher/libraries" \
  --test
```

- 基本构建核对 AE2、Forge 1614 和 Guava 17.0。加 `--test` 还需要 AE2FC、fastutil 8.5.12，运行隔离测试和字节码对比。加 `--java17 /path/to/jdk-17/bin/java` 可在第二个 JVM 上重复行为测试。
- 默认写入全新的 `build/`。重跑时使用 `--out build-next`。工具拒绝覆盖已有目录或写入 `mods`，不会替换服务器文件。
- 唯一应放入服务器模组目录的产物为 `build/appliedenergistics2-rv3-beta-695-GTNH.jar`。另一个文件 `BuildAE2Patch.jar` 是离线生成器。
- 运行中的 AE2 可以使用原版客户端。无需在客户端安装生成器。本项目与 [ME Reshuffle](https://github.com/zhitian111/me-reshuffle) 各自独立。

| SHA-256 | 值 |
| --- | --- |
| 必须提供的原版 AE2 | `1601d33565f40478a073327ab50f76a127063b8917e3a192e302d54e0ac70a44` |
| 使用 JDK 25.0.1 构建的 v4 参考产物 | `13e122f9dcae1bea2e1e8eb2977bb56e25710546e597ec4bad6f6840e894e0d4` |

## 部署与回退

1. 建立独立测试服，正常保存并停服。备份世界、配置、启动参数及原版 AE2。把备份移到 `mods` 外，确保目录里只有一个 AE2。
2. 用生成的 AE2 替换原版。先用默认参数运行完整生产周期，观察真实的补货任务。确认服务端日志有 `[AE2-284]` 或 `[AE2-284-IF]`。没有样本时不能推断优化可用。
3. 对照终端库存、自动合成及机器实际能提取的数量。若相关记录出现 `mismatch>0`，保留检查模式或关闭库存优化，先排查分区、只写存储和子网。零差异只覆盖观察到的时刻。
4. 按需在启动命令的 `-jar` 之前添加 JVM 参数，重启后逐项测试。只有同负载下的计时才有可比性。若补货异常，设置 `-Dgtnh284.ae2=off` 后重启。彻底撤销需停服恢复原版 JAR 并移除相关参数。

## 运行参数和代价

| JVM 系统属性 | 取值与作用 |
| --- | --- |
| `gtnh284.ae2` | 默认 `check` 比较可见库存和模拟可提取量。`off` 停用库存优化和诊断。`fast` 同时为库存维持器和物品输出总线启用可见库存快照。 |
| `gtnh284.ae2.cells` | 默认 `off`。`filter` 需要全局 `fast`，用 256 位过滤器排除不可能命中的物品键。哈希碰撞仍查原表，删除后旧位保留。 |
| `gtnh284.ae2.fluidBus` | 默认 `off`。`pair` 需要全局 `fast`。同一流体输出总线任务在同一监视器上建立第二份库存模型时，复制第一份模拟结果。 |
| `gtnh284.ae2.iface` | 默认 `check`，可选 `off`、`guard`、`pair`。后两项需要全局 `fast` 和明确的位置白名单。`guard` 在找不到精确样板和发射器时跳过新任务。`pair` 还会复用本任务的首次模拟结果。 |
| `gtnh284.ae2.iface.at` | 加号连接多个位置，不含空格。省略时不会主动跳过接口合成。 |

**风险**　打开任一需要 `fast` 的子选项也会开启库存维持器和物品输出总线的快照。某些设备能显示库存却无法提取，可能导致错误的补货规划。`guard` 可能误伤使用特殊匹配或动态样板的合成。`pair` 假定同一次构造期间库存稳定。它不跨任务复用模型。使用前请确认这些假设对你的网络成立。

### 接口选择器

下表均为虚构示例。先启用检查模式，把服务端日志中的 `at=` 值与实际方块逐一核对。执行 `python3 summarize.py /path/to/server.log` 可汇总接口事件。输出含坐标和 P2P 频率，公开前请脱敏。

| 类型 | 选择器示例 |
| --- | --- |
| 普通整方块接口 | `0,100,64,200` |
| 普通面板接口 | `0,100,64,200,part,NORTH` |
| 二合一整方块接口 | `0,100,64,200,dual` |
| 二合一面板 | `0,100,64,200,dual-part,SOUTH` |
| 二合一 P2P 端点 | `0,100,64,200,dual-p2p,UP,in,9000000001` |

已在测试副本中确认补货路径安全后，单个普通接口的示例配置如下。

```text
-Dgtnh284.ae2=fast
-Dgtnh284.ae2.iface=guard
-Dgtnh284.ae2.iface.at=0,100,64,200
```

## 验证范围与归属

测试使用真实 AE2 类及替代的世界、设备和网络环境，覆盖版本与覆盖写入保护、同键碰撞、大数量、不同网格、断线、P2P 映射、原有任务和发射器。相同监视器上的流体任务测试中，1,024 个条目触发的模拟调用从 2,048 次降到 1,024 次。该数字仅代表该项测试。测试没有运行完整 Forge 服务器。

非官方项目。感谢 [Applied Energistics 2 GTNH 分支](https://github.com/GTNewHorizons/Applied-Energistics-2-Unofficial) 和 [AE2 Fluid Crafting Rework](https://github.com/GTNewHorizons/AE2FluidCraft-Rework)。本仓库源码采用 [LGPL-3.0-only](LICENSE)。不附带 Minecraft、Forge、AE2、AE2FC 或其他上游二进制文件。原项目的代码和资源保留各自的许可。
