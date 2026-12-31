# GTNH AE2 Patch v7

[中文](README.md) · [License](LICENSE)

Experimental server-side patch generator for **GT New Horizons 2.8.4**, Minecraft 1.7.10, AE2 rv3-beta-695-GTNH and AE2FC 1.4.120-gtnh. It targets repeated inventory scans during automatic crafting. It does not change storage layouts or GregTech structure checks.

## v7 · Wireless crafting and pinned items

[Source](v7/Upgrade.java) · [Build and rollback notes in Chinese](v7/README.md)

The AE2FC item monitor now batches background changes every eight ticks, including wireless crafting and both fluid pattern variants. Changes attributed to the viewer get priority. Stable pins trigger fewer full synchronizations. In an offline test with 400 consecutive ticks of changes, the wireless window requested 50 lists instead of 400. Measure tick time separately on your server.

**Upgrading from v6 only requires replacing the server AE2FC jar.** For a first build, run the v6 steps below, keep its AE2 and GregTech outputs, then run the following command at the repository root. Install the AE2FC jar printed on the last line in place of the v6 AE2FC output. Keep one jar per mod and leave clients unchanged.

```bash
bash v7/build.sh
```

## v6 · AE2, GregTech and AE2FC

[v6 documentation in Chinese](v6/README.md) · [Offline tests](v6/tests/)

This version targets AE2 inventory notifications, GT ME item input buses, idle multiblock checks and cover iteration. AE2FC reuses the same monitor within one fluid transfer. Use GTNH 2.8.4 with GregTech 5.09.51.482. The v4 and v5 steps below produce intermediate files. Only install the three replacement jars from v6/build/candidate on the server. Clients keep their stock mods.

Use a clean checkout, Bash, Python 3.10+, JDK 25 and Java 17. Adjust the Linux PrismLauncher paths below. Stop and back up the server before replacing jars. Test on a world copy first.

```bash
export P="$HOME/.local/share/PrismLauncher"
export M="$P/instances/GT_New_Horizons_2.8.4_Java_17-25/.minecraft/mods"
export JAVA17=/usr/lib/jvm/java-17-openjdk/bin/java
export PATH="$P/java/java-runtime-epsilon/bin:$PATH"
python3 build.py --jdk "$P/java/java-runtime-epsilon" --mods "$M" --libraries "$P/libraries" --test
bash terminal/check.sh "$M/ae2fc-1.4.120-gtnh.jar" build
bash v6/candidate.sh
```

## New in v5 · AE2FC pattern terminals

The repository now includes a separate server patch for AE2FC 1.4.120-gtnh. The AE2 generator and output are unchanged from [v4](https://github.com/zhitian111/gtnh-ae2-patch/tree/v4). Existing v4 installations only need to replace AE2FC. Keep the original client.

Both regular and extended fluid pattern terminals prioritize changes attributed to the current player on the next container update. Background changes are batched every eight ticks (about 400 ms at 20 TPS). The item packet buffer keeps the latest count for repeated changes in those windows. Continuous interaction may still request inventory every tick. Offline tests measured 50 list reads over 400 continuously dirty ticks per idle terminal, down from 400. This measures calls, not server tick time.

From the repository root, use Bash, Python 3 and a full JDK 25 on PATH. Provide an absolute path to the original jar and a fresh output directory name.

```sh
bash terminal/check.sh "/path/to/mods/ae2fc-1.4.120-gtnh.jar" build-next
```

Test on a copy first. Stop the server, back up the original outside mods and replace it with `terminal/build-next/ae2fc-1.4.120-gtnh.jar`. Do not install duplicate jars. Restart with `-Dgtnh284.ae2fc.disableThrottle=true` to bypass both terminal changes. Restore stock AE2FC to roll back completely. The AE2 flags and build below are independent.

## Infinite power in v4

When the current grid reports `getHasInfiniteStore() == true`, the controller returns zero external power demand without walking the energy network. This change applies only to `TileController.getFunnelPowerDemand(double)`. The controller checks the flag on every query and keeps the original finite-power and unavailable-grid behavior.

**This shortcut is always active**, including in check mode and with `-Dgtnh284.ae2=off`. To remove it, restore stock AE2 or build [v3](https://github.com/zhitian111/gtnh-ae2-patch/tree/v3) after stopping the server. Build v4 directly from stock 695. It includes the v3 inventory changes.

The offline suite exercises the actual controller method with ordinary power, 10,001 consecutive infinite-power queries, flag removal, a disconnected grid and a replacement grid. Check external power delivery before and after removing the infinite source on a test server.

## Build and test AE2

Use Python 3.10+, a full JDK 25 and a local installation of GTNH 2.8.4. The script reads local jars and verifies pinned inputs. It never installs the result or downloads dependencies.

```sh
python3 build.py --jdk "/path/to/jdk-25" \
  --mods "/path/to/instance/.minecraft/mods" \
  --libraries "/path/to/PrismLauncher/libraries" \
  --test
```

The build needs Forge 1614 and Guava 17.0 in the launcher libraries. Tests also use fastutil 8.5.12 and AE2FC. Add `--java17 /path/to/jdk-17/bin/java` to repeat behavior tests on Java 17. Use a fresh directory via `--out build-next` for a second build. Input and reference output hashes are in the [Chinese guide](README.md).

1. Use a disposable server copy and back up the entire world, startup settings and original jar. Stop the server cleanly.
2. Replace AE2 on the server with **only** `build/appliedenergistics2-rv3-beta-695-GTNH.jar`. Keep other copies outside the mods folder. Keep clients on original AE2. Never install the generator in mods.
3. Start with the default check mode. Run representative crafting workloads. Review `[AE2-284]` and `[AE2-284-IF]` log lines. Run `python3 summarize.py server.log` for interface events. Redact coordinates and P2P frequencies before sharing. Missing samples are inconclusive.
4. If visible and simulated counts disagree, avoid fast mode. Confirm actual deliveries, especially across subnets and write-only storage. Add JVM options before `-jar` and restart to change modes.
5. Set `-Dgtnh284.ae2=off` to disable inventory optimizations and diagnostics. For a full rollback stop the server, restore the original jar and remove the flags.

## Modes and limitations

- Default `-Dgtnh284.ae2=check` preserves simulated extraction and logs mismatches. **Every use of fast mode enables visible-stock planning for level maintainers and item export buses.** Stock that is visible but cannot be extracted may cause incorrect plans.
- `-Dgtnh284.ae2=fast` allows `-Dgtnh284.ae2.cells=filter` for negative item lookups and `-Dgtnh284.ae2.fluidBus=pair` for repeated planning passes by fluid export buses. Both options default to off.
- `-Dgtnh284.ae2.iface=check` is the default. Modes `guard` and `pair` require global fast mode and an explicit position list such as `-Dgtnh284.ae2.iface.at=0,100,64,200`. Separate selectors with `+`. Use exact `at=` values from diagnostics, including side and frequency for P2P parts. See the [selector examples](README.md#接口选择器).
- Guard skips a new request with no exact pattern or emitter. Special providers may still be able to craft it. Interface pair mode includes guard. Both pair paths copy the first simulation into a second model within the same job and monitor, assuming stable contents during construction.
- Tests run with real AE2 classes and stand-ins for selected dependencies. They do not boot the modpack or guarantee a TPS improvement.

Independent project under [LGPL-3.0-only](LICENSE). Upstream projects include [AE2 GTNH](https://github.com/GTNewHorizons/Applied-Energistics-2-Unofficial) and [AE2FC](https://github.com/GTNewHorizons/AE2FluidCraft-Rework). Upstream binaries and game assets are excluded.
