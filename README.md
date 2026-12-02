# Feint Client

Feint Client is a Fabric client mod for Minecraft: a liquid-glass click GUI (Right Shift), an animated title screen and
loading screen, and over 200 modules across Combat, HvH, Movement, Render, Cosmetics, World, Player, HUD and Client.
It supports three Minecraft versions from one codebase, in two editions:

| Minecraft | Java | Full | Legit |
|-----------|------|------|-------|
| 1.21.11   | 21   | `feint-client-1.21.11.jar` | `feint-client-legit-1.21.11.jar` |
| 26.2      | 25   | `feint-client-26.2.jar`    | `feint-client-legit-26.2.jar`    |
| 26.3      | 25   | `feint-client-26.3.jar`    | `feint-client-legit-26.3.jar`    |

**Legit** is built from the same source with every cheat left out at compile time (no Combat, Movement, World or
automation modules, no ESP). It only has visuals, cosmetics and HUD.

**Heads-up:** the Full edition's Combat, HvH, Movement, Player and World modules (Kill Aura, Reach, Fly, Velocity,
Scaffold, Nuker and so on) change what your client sends to servers. Many servers ban for them.

## Installing

The easiest way is the [Feint Client Launcher](https://github.com/OWNER/feint-client-launcher/releases): it installs
Minecraft, Fabric, Java and the mod for you.

To install by hand:

1. Install [Fabric Loader](https://fabricmc.net/use/) 0.20.1 or newer for your Minecraft version.
2. Download [Fabric API](https://modrinth.com/mod/fabric-api) for the same version.
3. Download the Feint jar for your version from the [releases page](https://github.com/OWNER/feint-client/releases).
4. Put both jars in your `.minecraft/mods` folder and launch the Fabric profile.

## Building from source

### Requirements

- **JDK 25** for 26.2 and 26.3, and **JDK 21** for 1.21.11. Gradle downloads them by itself if they are missing.
- An internet connection on the first build (Minecraft and Fabric are downloaded from `maven.fabricmc.net`)

### Build

```sh
./gradlew :26.2:build      # one version
./gradlew :26.3:build
./gradlew :1.21.11:build
./gradlew build            # all three

./gradlew build -Pedition=legit   # the Legit edition of all three
```

On Windows, use `gradlew.bat` instead of `./gradlew`.

The jars are written to `versions/<minecraft version>/build/libs/` (Legit: `build-legit/libs/`). When the launcher
repository is checked out next to this one (`../feint-client-launcher`), each build also copies its jar into the
launcher as `feint-client-<version>.jar` or `feint-client-legit-<version>.jar`.

### Run in development

```sh
./gradlew :26.2:runClient
./gradlew :26.2:runClient -Pworld="New World"   # load straight into a save
```

Dev-only checks (each launches the game, then exits on its own):

```sh
./gradlew :1.21.11:runMixinAudit  # applies every mixin up front and reports any that fail
./gradlew :1.21.11:runShots       # screenshots the title screen, menus and loading screen into run/screenshots,
                                  # and logs each screen's frame rate ("[feint] perf ...")
./gradlew :1.21.11:runWorldTest   # makes a test world, turns modules on, screenshots it and reports module errors
./gradlew :1.21.11:runWorldTest -PworldModules=ALL "-PworldSkip=Freecam,Blink,Auto Leave"
```

## How multi-version works

The code in `src/` is written against **1.21.11**. Each version in `versions/` is a Gradle subproject that runs the
shared `build.gradle`. Before compiling, the source is copied to `versions/<version>/build/ported` with that version's
changes applied, in layers (26.3 builds on top of 26.2):

- **`renames.txt`**: whole-word renames for classes and methods Mojang renamed (for example
  `GuiGraphics -> GuiGraphicsExtractor`). Lines starting with `re:` are regular expressions.
- **`src/`**: whole files that replace the shared file at the same path, for code that really differs.
- **`removed.txt`**: shared files left out of that version (1.21.11 stand-ins the newer game already has).
- **`mixins-add.txt`**: mixins only that version has.
- **`shaders.txt`** (26.3): converts the shaders to 26.3's GLSL format.

Shaders can also use version blocks (`//? if >=26.3 { ... //?}`).

## Project layout

| Path | Contents |
|------|----------|
| `src/main` | Core framework with no Minecraft dependency: modules, settings, config, events, share codes |
| `src/client` | The mod itself: modules, mixins, rendering, shaders, GUI and HUD |
| `src/client/java/dev/feintclient/core/client/FeintCoreClient.java` | Entrypoint. Every module is registered here |
| `src/client/java/dev/feintclient/client/` | Feint's title screen, start-up animation, theme and Feint-only modules |
| `src/compileStubs` | Compile-only Baritone stubs for the optional Baritone integration |
| `versions/` | Per-version Gradle properties and port rules |
| `gradle/edition.gradle`, `gradle/legit-removed.txt` | How the Legit edition is built and what it leaves out |
| `licenses/` | Licenses of bundled third-party files |

Code that only the Full edition may contain is either listed in `gradle/legit-removed.txt` or wrapped in
`// <cheats>` ... `// </cheats>` marker lines. The build stops if a marker is left open.

Settings are saved in `config/feintcore/` (Legit: `config/feintcore/legit`).

## Network use

Nothing phones home. Things that do touch the network, all optional:
- Music: looks up synced lyrics on LRCLIB.
- Custom Models: downloads the built-in sample avatar from GitHub when you pick it.
- Baritone: downloads Baritone from its GitHub releases when you enable it.
- Custom Discord Status: talks to the local Discord app only, and only once you enter a Discord application ID.

## Credits

Feint Client is made by **entanglings**, **excaliboar** and **frzenex**.

Feint Client is built on [Temple.nz](https://temple.nz) ([source](https://github.com/Imperialgfx/templenz)): thanks to the
Temple.nz team for the code base and the inspiration. Temple.nz is MIT-licensed; its copyright notice is kept in
[LICENSE](LICENSE).

## License

Released under the [MIT License](LICENSE). Bundled third-party licenses are in [`licenses/`](licenses).
