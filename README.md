# SLCat City Facilities

**Chinese traffic signals, countdown displays, poles and a configurable controller cabinet for Minecraft.**

<p align="center">
  <img src="./assets/readme/hero.svg" width="100%" alt="SLCat City Facilities — a vertical traffic signal head with the green lamp lit beside a two-digit countdown display reading 05">
</p>

SLCat City Facilities (`slcat 的城市设施`) puts the hardware of a Chinese road junction into Minecraft: signal heads you assemble from poles, arms and brackets; pedestrian signals with countdowns; and a traffic controller cabinet that runs a real timing plan. One shared source tree builds every supported Fabric and NeoForge target, so the same behaviour ships to all of them.

**Modular barrier gates:** place a motor, then build its arm from individual rod blocks. The same motor automatically supports straight arms or a player-positioned folding joint. Extend either side of the joint; only a continuous connected chain moves. Right-click to raise/lower with animated collision and anti-pinch handling, then edit the rods again once lowered. See [barrier details](docs/BARRIERS.md).

**Parking and license plates** — Bind plates to vanilla vehicles, configure entry/exit recognition and safety areas, and connect several recognizers to one barrier. The parking server manages capacity, resident plates, occupancy and logs. Four display states have editable text and row colors. Three models and 5° rotation remain available. See [parking setup](docs/PARKING.md).

## What is in the box

**Signal hardware** — pole base, pole and arm segments, a top cap, thin pedestrian poles, and a double-signal pole that mounts two heads on a single block centre.

**Signal heads** — vertical, horizontal and pole-mounted heads, pedestrian signals with the countdown placed above or below, and a standalone two-digit countdown display.

**Control** — traffic and parking cabinets, a Linker for signal and parking connections, and a configuration wrench for device settings.

**Signal faces** — five patterns (circle, left, straight, right, U-turn) in four states (red, yellow, green, off), with optional embedded digits in the face.

**Vehicles** — All eight builds include the two-seat Yaosun S7 R and five-seat Youli S12. The [vehicle guide](docs/VEHICLES.md) covers deployment, tuning, drifting, shared music, lighting and lap timing.

## What it looks like

These are real captures from the 1.21.11 NeoForge client checks, not mock-ups.

<p align="center">
  <img src="./assets/readme/screen-signal.png" width="100%" alt="Signal Settings screen: controller address, group path, pattern, colour, embedded digits, yellow flash, nine-second warning and three-second blink">
</p>

*Signal settings. The header names the controller the head is bound to and the group path it belongs to. Below: pattern, colour, embedded digits, yellow flash, the nine-second warning, and the three-second blink mode.*

<p align="center">
  <img src="./assets/readme/screen-controller.png" width="100%" alt="Controller Timing screen: a list of four stages with green, yellow and clearance seconds and a green group list">
</p>

*Controller timing. Stages run in order; each stage releases its green groups, then the shared yellow and clearance intervals apply.*

<p align="center">
  <img src="./assets/readme/screen-groups.png" width="100%" alt="Select Group screen: a folder list on the left, groups on the right, with new folder, search, rename, delete and move actions">
</p>

*Group catalogue. Signals join named groups; groups live in folders, can be searched, renamed and moved, and a plan refers to them by identity, so reorganising never disturbs a plan that already runs.*

## How signal control works

1. Place the poles and signal heads, then put down one traffic controller cabinet.
2. Use the **signal linker** on both ends — the head and the cabinet. Both chunks have to be loaded, the two blocks have to be within 128 blocks, and the player has to be allowed to edit them.
3. Use the **configuration wrench** on a head to choose its pattern, colour, embedded digits, yellow flash, blink mode and group.
4. Open the cabinet to build the **timing plan**: an ordered list of stages, each releasing one or more groups for 1–600 seconds, plus the yellow and the clearance interval (1–10 seconds each).
5. Organise groups and folders however you like. Renaming or moving a group does not break a plan that already references it.

Each head counts down its own phase, so a junction and its countdown displays stay in step.

## Three-second blink modes

The last three seconds of a red or green countdown can blink. The option has three states, and the nine-second warning remains an independent switch.

<p align="center">
  <img src="./assets/readme/blink-modes.svg" width="100%" alt="Comparison of three blink modes: off keeps both lamps solid, red plus green blinks both lamps, and green only keeps the red lamp solid while the green lamp blinks">
</p>

| Mode | Red lamp, last 3 s | Green lamp, last 3 s |
| --- | --- | --- |
| Off | steady | steady |
| Red + green | blinks | blinks |
| Green only | steady | blinks |

Existing worlds keep whatever they had saved; the option is stored per signal head.

## Supported targets

Road markings have their own tools and virtual marker points: paths, arrows, graphics, text, regions and parking layouts follow the road surface without replacing blocks. The complete catalogue, editing rules and measured verification are in [docs/road-markings/IMPLEMENTATION.md](docs/road-markings/IMPLEMENTATION.md).

Every row is built and checked in CI, with the toolchain pinned per target.

| Minecraft | Loaders | Java |
| --- | --- | --- |
| 1.20.1 | Fabric | 17 |
| 1.20.4 | Fabric | 17 |
| 1.21.1 | Fabric, NeoForge | 21 |
| 1.21.11 | Fabric, NeoForge | 21 |
| 26.1 | Fabric, NeoForge | 25 |

[`targets.json`](targets.json) lists the loader and API versions used for builds. Each NeoForge build accepts that NeoForge version or newer for the exact Minecraft version listed. The 26.1 build uses a beta loader.

## Install

There is no GitHub Release yet. Pick either route:

**From CI.** Open the [latest workflow run](../../actions/workflows/build.yml), download the artifact named `slcatcityfacilities-<target>` and take the jar out of the archive. Replace `<target>` with an id from the table above, for example `1.21.11-neoforge`.

**From source.** Build it yourself — see below.

Then drop the jar into your `mods` folder. Fabric targets also need **Fabric API**. Use the Java runtime the game itself needs: 17 for 1.20.1 and 1.20.4, 21 for 1.21.1 and 1.21.11, 25 for 26.1.

## Build from source

You need JDK 17, 21 and 25 available, plus Python 3 for the verification scripts.

```powershell
.\gradlew.bat --version
.\gradlew.bat build --console=plain
```

`build` compiles the shared sources for the chosen target and runs the shared timing, catalogue, parking and road rule checks. To work on a single target, prefix the task with its id:

```powershell
.\gradlew.bat :1.21.11-neoforge:build
.\gradlew.bat :1.21.11-neoforge:runClient
.\gradlew.bat :1.21.1-fabric:runServer
```

Release jars land in `versions/<id>/build/libs/`, run directories in `versions/<id>/run/client` or `run/server`. The default editing target is `1.21.11-neoforge`.

## Verify a build

A test build is not a release build. After any test run, execute the plain `build` and the artifact check again before you ship a jar.

```powershell
python -X utf8 tools/verify_artifacts.py 1.21.11-neoforge
python -X utf8 tools/verify_network.py 1.21.11-neoforge
python -X utf8 tools/smoke_client.py 1.21.11-neoforge
python -X utf8 tools/smoke_server.py 1.21.11-neoforge
```

Extra regression runs are opt-in:

```powershell
.\gradlew.bat :1.21.11-neoforge:runGameTestServer -PsignalGameTests
.\gradlew.bat :1.21.11-neoforge:runClient -PsignalClientTests
.\gradlew.bat :1.20.1-fabric:runClient -PsignalLegacyModelTests
```

The client checks bake the real models, compare pixel lighting, digit and link geometry and GUI behaviour, and save screenshots. `smoke_client` verifies the entrypoints and the atlas, then closes the window it opened. `smoke_server` needs an existing EULA acceptance in the run directory, uses a loopback address, a temporary port and a throwaway `skeleton-smoke` world, and sends `stop` once the server reports ready — it is not meant to manage a live player server. 1.20.x and 1.21.1 use `signalLegacyModelTests`; the newer clients use `signalClientTests`.

Earlier verification is recorded in [docs/VERIFICATION.md](docs/VERIFICATION.md); current road marking results, including eight-target native runs and release checks, are in [docs/road-markings/IMPLEMENTATION.md](docs/road-markings/IMPLEMENTATION.md).

## Repository layout

| Path | Contents |
| --- | --- |
| `targets.json` | The eight targets: Minecraft version, loader, Java toolchain, exact loader and API versions. |
| `settings.gradle`, `stonecutter.gradle` | Stonecutter 0.9.7 targets and the edit baseline. |
| `fabric-legacy.gradle`, `fabric-modern.gradle`, `neoforge.gradle` | The three loader build flows. |
| `build-logic/` | Shared compile, metadata, run and check conventions. |
| `src/main/java` | Shared business logic; per-loader Java adapters live in the same source set behind conditions. |
| `src/main/resources` | 5354 canonical assets and models, hashed in `docs/migration-source.json`. |
| `platform/` | Loader metadata and the legacy render shaders. |
| `tools/` | Python verification, smoke and asset-import scripts. |
| `docs/`, `specs/` | Architecture, security, style, verification, and the migration record. |

## Development environment

The launcher generates the untracked root `gradle.properties` and `.gradle/config.properties` from `gradle/project.properties` plus a local, untracked `.local/environment.json`. Run `.\gradlew.bat --version` once after creating or changing that file; afterwards IDEA can import or build the project directly. Command line builds keep using `gradlew.bat`.

<details>
<summary>Local environment file and IDEA setup</summary>

```json
{
  "gradleUserHome": "E:/gr123",
  "java17": "E:/path/to/jdk17",
  "java21": "G:/path/to/jdk21",
  "java25": ".local/jdks/zulu25.36.205-ca-jdk25.0.4.1-win_x64",
  "proxy": "http://127.0.0.1:7897"
}
```

`proxy` may be empty for a direct connection. The launcher never changes system environment variables. The Gradle distribution, dependencies, daemon and library caches go to `gradleUserHome`; the JVM temp directory, `user.home`, `APPDATA` and `LOCALAPPDATA` stay inside the project's `.local/`.

The launcher runs Gradle on JDK 21; the per-target compiler and game runtime still use JDK 17, 21 or 25 as listed above. After changing the launcher JVM, use `--no-daemon` for the first build to avoid reusing an old daemon with a different process environment.

In IDEA the Gradle JVM comes from `GRADLE_LOCAL_JAVA_HOME` in `.gradle/config.properties`, and the Gradle user home is the one above. Shared properties belong in `gradle/project.properties` — the root `gradle.properties` is generated, so never edit it, and do not run the legacy upstream batch files.

`.run/` holds a client and a server run configuration for all eight targets. They launch the matching Gradle task with a full runtime classpath and resolve everything through `$PROJECT_DIR$`, so they are portable. If the list looks stale after the first import, reload the Gradle project.

</details>

## Compatibility and limits

- Only the exact Minecraft versions listed above are targeted; there are no version ranges.
- Fabric targets require Fabric API. NeoForge targets need nothing extra.
- A plan needs at least one stage. Stage duration is 1–600 seconds; yellow and clearance are 1–10 seconds each. The number of stages is bounded by the transfer budget, not by a business rule.
- A head can only be linked to a controller within 128 blocks, and both chunks have to be loaded.
- Group names accept 1–64 visible characters and must be unique inside their folder.
- Interface text ships in English and Simplified Chinese. Group and folder names are free text and are never translated.
- Editing requires permission on both endpoints. The server re-validates every change and reports failures as translatable messages.

## License

Released under the **GNU Lesser General Public License v2.1** — see [LICENSE](LICENSE).

The build also repackages the upstream MultiLoader template attribution (CC0) from [`licenses/`](licenses) into `META-INF/licenses` inside every jar.

## Further reading

- [Architecture](docs/ARCHITECTURE.md) — module boundaries, the shared source set, and per-loader adaptation.
- [Verification](docs/VERIFICATION.md) — what was actually run, on which target, with logs.
- [Migration baseline](docs/MIGRATION-BASELINE.md) — behaviour comparison against the original NeoForge mod.
- [Security](docs/SECURITY.md) and [style](docs/STYLE.md) — contribution expectations.
- [Multiloader migration spec](specs/001-multiloader-migration/requirements.md) — requirements, design and task list.
- [Template origin](TEMPLATE.md) — the upstream project this build structure came from.

---

[中文说明](README_ZH.md)
