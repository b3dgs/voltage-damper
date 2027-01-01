# Voltage Damper game design

## REQ-01 Initial scene

The first playable frame shows the board `radio` under its zooming view, lit, with pulses of current running on its
traces, the field of power of the player and two Solderers, and the interface over it: the map of the board with the
units and the frame of the view, the gauge of the zoom and the button of the themes of colors. The player selects a Solderer, orders it, and switches the
relay diodes: see [No power, no control](#no-power-no-control). There is no goal, no text and no sound yet. The operating system controls exit.
Desktop covers the primary display at its current mode. Android, in landscape, fills the
activity window, hides system bars and resumes after backgrounding. iOS fills its
window, in landscape, and resumes the same way. A web page is filled by the frame.
The game never requests a video mode switch. The desktop window title is the
localized game title. The state lives in
[FirstScene](../game/src/main/java/com/b3dgs/voltagedamper/scene/FirstScene.java): it counts
the update steps and the simulated seconds, advances the pulses, the view and the match, and draws them. It is the
rendering proof of REQ-36 and REQ-37 of [design.md](design.md): see [Board view](#board-view).

## Launch

[Game.java](../game/src/main/java/com/b3dgs/voltagedamper/Game.java) gives the launchers
of the engine all they need, the same on every platform:

- `Game.createOptions()`, the `LaunchOptions`: the title of the strings in the
  language of the system, the display request (`FULL_WINDOW`), the update rate,
  and the resources of the game (`context.getOptions().shaders()` in a scene,
  where the renderer reads the shaders of the custom filters too).
- `Game.create(context)`, the `GameFactory`: the first scene, from the
  `GameContext`, which holds the platform, the renderer, the frame to draw
  (`getWiring().getCommands()`), the devices, the sound output and the saves.

The launcher opens and closes all of these, and the first scene gives the frame
the size of the surface when it is entered. The launch gives no name to the
saves, which then stay in memory: a game that saves adds
`withStorage("<name>")` to the options.
Desktop starts with the `DesktopLauncher` of the engine, which draws with OpenGL
where it is available and with AWT otherwise; the argument `--awt` of the JAR
takes AWT. Android extends the `GameActivity` of the engine, and iOS its `GameApplication`. A web page starts with the
`WebLauncher` of the engine: it has no class path, so its launcher gives `Game.createOptions(resources)` the files
beside the page, and asks for no full screen, which stays with the browser. The engine sets the language of the browser
once the options are made: the title of the page is the English one, and the texts a scene loads are in the language of
the player. `GameTest` launches the game without a window, with `GameLaunch`
on the headless platform of `lionengine-test-support`.

## Packages

Each module has its own package tree under `com.b3dgs.voltagedamper`, one package per
responsibility, each with its `package-info.java`; a test is in the package of
the class it tests. The shared logic of the `game` module:

| Package | Role | May call |
|---|---|---|
| `com.b3dgs.voltagedamper` | `Game`, what the launchers and the editor call: update rate, resources, launch options, first scene. It holds no rule of the game | All the packages below |
| `com.b3dgs.voltagedamper.scene` | The scenes: their state and the frame they draw. `FirstScene` | `board`, `world`, `view`, `input`, the engine |
| `com.b3dgs.voltagedamper.board` | The board of a match: its file (`BoardLoader`, `StartLoader`, `Board`, `Footprint`, `Trace`, `Placement`, `Source`, `UnitStart`) and the current that runs in it (`Pulses`). No drawing | The engine |
| `com.b3dgs.voltagedamper.power` | What is powered on a board and the fields where the units obey: `PowerGrid`. No drawing | `board` |
| `com.b3dgs.voltagedamper.world` | The match on a board: its units, their orders and their charge (`World`, `Unit`), the ground they move on (`Ground`). No drawing | `board`, `power`, the engine |
| `com.b3dgs.voltagedamper.view` | What the player sees of a board: the view (`BoardView`), its pictures (`BoardTextures`) in the colors of a theme (`Theme`, `Themes`), the drawing with its lights (`BoardPainter`), the field of power (`FieldPainter`), the units (`UnitPainter`) and what the player points at (`Marks`), the interface (`Hud`), all held by `BoardScreen` | `board`, `power`, `world`, the engine |
| `com.b3dgs.voltagedamper.input` | The actions of the player, what they do to the view (`Controls`) and the orders they give (`Commander`) | `power`, `world`, `view`, the engine |
| `com.b3dgs.voltagedamper.strings` | The texts the player sees: `Strings` | The engine |

Add a package for each new subject (for example `world`,
`audio`, `save`) with its row here; no package calls the root one. The resources
are in the folder of the root package (`Game.RESOURCES`), the strings files in
its folder `strings/`.
The other modules have one or two classes and one package each, `desktop`,
`editor`, `android`, `ios` and `web`: split one by the same rule when it grows, for example
the playtest hooks of `editor` from its actions and trait factories.

## Update rate

`Game.RATE` in [Game.java](../game/src/main/java/com/b3dgs/voltagedamper/Game.java) is
the one place that sets the fixed steps per second (60). The loop takes it
from the launch options, the engine defaults otherwise (no frame rate cap:
the display paces the frames). `GameTest` runs the logic on a simulated clock
at `Game.RATE` and at 50. The playtest hook gives the editor the same rate
(`getUpdateRate`), so a playtest script counts the steps of the game.

## First scene check

[first-scene-check.json](../game/src/test/resources/first-scene-check.json) is
the one acceptance check of the first frame, version 2, named `board-view`:

- `aspect` (optional): the `width` and `height` ratio of the logical frame. The
  readers look for the largest centered rectangle of that aspect in the capture.
  The board view gives none: its frame is the whole display.
- `regions`: one or several, each with a `name`; its place `x`, `y`, `width` and
  `height` in fractions of the frame, from the top left; and the share of its
  pixels within `tolerance` of `color` on each channel, which must be between
  `coverage` and `most`. The board view has three: `not-black` (at most a tenth of the display is black), `board`
  (the green of the solder mask on a third of the display at least, whatever the lamp does to it) and `map` (the
  same green in the part of the map of the interface that every display from 4:3 to 21:9 has at the same place).

The desktop screen test (`-DscreenTest=true`) and
[check-android.py](../scripts/check-android.py) read it, and
[check-web.py](../scripts/check-web.py) and [check-ios.py](../scripts/check-ios.py) read it with the code of the
second. On iOS, the camera housing and the home indicator may hide
1.5 % of the screen, which the check leaves aside in each region. To replace it,
give the new scene a name, a description, its aspect when it has one, and the
regions that tell it from a wrong frame. A check these fields cannot express
changes the two readers, and their tests: `DesktopTest` and
[test_check_android.py](../scripts/test_check_android.py).

## Board view

`BoardView` holds the cell at the center of the frame and the zoom, counted in pixels per cell of a frame 720 pixels
high: 32 by default, up to 64, down to what shows the whole board. A display of another height shows the same part of
the board with more or fewer pixels (`getPixelsPerCell`), never a 720p picture enlarged: the frame has the size of the
display, and the board is drawn under a viewport of the engine whose zoom is the pixels per cell over the 64 of the
pictures. The view stops two cells past the edges of the board. The interface is drawn after it without viewport,
its sizes multiplied by the height of the frame over 720.

The pictures are exact where a cell takes 64 pixels of the display (the default view of a display 1440 high, the
closest view of one 720 high) and at whole ratios of it. Elsewhere the engine samples them with the nearest pixel,
so thin lines shimmer while the zoom moves and look rough at ratios such as 0.75: the smooth sampling asked in
[lionengine issue 1534](https://github.com/b3dgs/lionengine/issues/1534) is what REQ-36 waits for, and nothing in
the game works around it.

The board is drawn in two layers, its squares then its components, each with a normal map, then the dark out of the
field of power and the units over it. They are lit by an ambient color, a lamp that drifts over the view and the
lights of the powered light-emitting diodes and large components. The pulses glow over the
lights, added to the frame. `Pulses` moves one pulse per trace in the update step, from the steps played only; a pulse
shows only on a trace where the current runs, between two powered components or from a source to one.

A theme gives the board its colors: `themes/themes.json`, format `game.themes`, lists them, the default one first,
each with the colors of its pictures (`mask`, `copper`, `silk`, and `finish`, `tin` or `gold`, for the bare metal),
of its lights (`bench`, `ambient`, `lamp`, `power` and `signal` for the pulses) and of the borders of the interface
(`accent`). The board has its squares and its small map drawn once for each theme; the normal maps and the components
are the same for all. The scene starts in the first theme and the player goes to the next one, the pictures of the
board loaded again; the button of the interface shows the color of the mask of the next theme. The field of power, the
units and the marks keep their colors in every theme.

The controls are the actions of `Controls`, bound in `input/controls.json`:

| Action | Keys | Mouse | Gamepad | Touch |
|---|---|---|---|---|
| Move the view | arrows, W A S D | drag with the left or the middle button | right stick, D-pad, or the cursor pushed to an edge | drag with one finger |
| Zoom | `+` and `-` (main row or numeric pad), Page Up, Page Down | wheel, on the pointer | triggers | pinch, which also moves |
| Put the view on a place | | press or drag on the map | | press or drag on the map |
| Default view | Home, Space | | Y | |
| Next theme of colors | T | press the button next to the gauge | Back | press the button next to the gauge |
| Point | | pointer | left stick moves a cursor | finger |
| Select a unit | | left click | A | tap |
| Order the selected unit | | right click, on the board or on the map | X | tap the bare board |
| Switch a relay diode | | left click | A | tap |
| Select nothing | | left click on the bare board | A on the bare board | |

A finger and the cursor reach wider than the mouse. The cursor appears in the middle of the view at the first use of
the gamepad, goes by itself to the unit or the relay next to it once its stick is released, follows that unit, and
hides when the pointer moves.

## No power, no control

The rule of REQ-20 to REQ-22 of [design.md](design.md), in `PowerGrid`, `World` and `Unit`, which change only in the
update step and by the orders of the player. There is one player, who owns everything on the board.

- **Power.** A Transformer joined to a source by a trace is powered. The power goes on along the traces, whatever their
  way, through every component in place, and stops at an empty footprint.
- **Field.** A powered Transformer gives a field of 15 cells around it, a powered relay diode one of 5. The field of the
  player is all of them together: a line of current runs along its edge, and the board is darker out of it.
- **Relay.** The player switches a relay diode off and on. Off, it is as one destroyed: it gives no field, and what was
  fed through it alone is fed no more. Its light is blue when it gives its field, red when it is off.
- **Order.** A unit obeys only in the field. It goes at 5 cells per second by the shortest way along 8 directions, around
  the components, to the free cell nearest to the place, where no other unit stands or goes. The place can be out of
  the field: its mark is then amber. An order the unit does not obey shows a red cross.
- **Out of the field.** A unit ends its order, then holds for what is left of its charge, 20 seconds when full, its gauge
  over it. At the end of the charge it goes dormant where it is, its order lost.
- **Covered again.** In a field again, the unit obeys at once, dormant or not, and wins 4 seconds of charge each second.

## Strings

One strings file per language (`en`, `fr`, `es`, `de`, `pt`, `it`) in
`game/src/main/resources/<package path>/strings/`, format `lionengine.strings`,
loaded by `Strings.load` with the engine `StringTableLoader` from the class
path, or from the files of the web page. English is the reference and the fallback. `StringsTest`
checks identical keys and placeholders with `StringTable.findProblems`, both ways,
and that every character is in `Strings.FONT_CHARACTERS`. The engine ships no font and no character set (the
agent pack says so), so the character set is the game's own choice: the one the
bitmap font must have, in cell order, printable ASCII then the letters of these
languages. The game draws no text yet.
The font itself is TO BE DEFINED.

## Assets

Every file under `game/src/main/resources` (and `desktop/src/main/resources` or
`android/src/main/assets` once they exist) has an entry in the `provenance.json`
of its folder: author, source, SPDX license and tools. Unlike the engine's
folder-wide `lionengine.provenance`, entries are per file (format
`game.provenance`), so a missing or unused entry is visible.
[check-assets.py](../scripts/check-assets.py) checks the entries, lowercase
hyphenated names and size limits per type, then validates the data files with
the editor; build it first with `mvn -q -DskipTests package`.
The pictures of the boards, of the components and of the glow are written by
[generate-board.py](../game/src/assets/generate-board.py) (Python with Pillow) from the sources of the boards,
`game/src/assets/boards/<name>.json`, the one file of a board written by hand: its size in cells, its
footprints (`small` 2 by 1, `medium` 2 by 2, `large` 4 by 4, `turned` a quarter turn), its traces, the components
in place, and, when it has some, its sources of power and the units in place. A source also holds what only the
pictures need: `nets`, each a trace the script routes between two points around the footprints and the other traces,
`decor` (labels, vias, test points, mounting holes, rows of pins and small soldered components, which block nothing),
and `fill`, the seed and the density of the decor the script scatters over the free places. The script writes the
board file the game reads, `boards/<name>.json`, format `game.board`, with the routed traces and without the decor,
and draws each board at 64 pixels per cell in squares of 16 cells, once for each theme of `themes/themes.json`
(`boards/<name>-<theme>-<column>-<row>.png`), with one normal map for all of them, its small map at 4
pixels per cell for each theme, and the sheet of the components and of the units with its normal map and
`parts/parts.json` (format `game.parts`),
the place of each one. Run it after a change of a source, of a theme or of a drawing; `--check` compares with the committed
files, `--preview <folder>` writes each board whole with its components, and
[test_generate_board.py](../scripts/test_generate_board.py) checks it against the committed files and the sizes the
game reads. The icons of the
desktop application, once the game has its own, live in
`desktop/src/main/package` under the same rules.
Provenance files and playtest scripts are development data: they are left out
of the desktop jar (shade filters of desktop/pom.xml), of the APK (packaging
block of android/build.gradle.kts), of the iOS application (resources of ios/build.gradle.kts) and of the web page
(`webAssets` of web/build.gradle.kts), and [check-apk.py](../scripts/check-apk.py) and
[check-web.py](../scripts/check-web.py) refuse a package or a page that holds one.

## Editor

The `editor` module is the engine editor with the extensions of this game,
never shipped: `java -jar editor/target/voltage-damper-editor.jar` opens its window, or
runs a command (`validate`, `serve`, `playtest`, `render`; `help` lists them). The root `.mcp.json` declares the agent server
`editor` on the game data; it needs `mvn -q -DskipTests package` first.
The playtest hook runs the initial scene, named `first-scene` in a script, and
reads the probes `steps` and `time`. Scripts live in `playtests/` beside the
game data, each with its provenance; `EditorTest` validates every data file
and runs the script `first-scene.json`; a new script gets its own test. The editor learns the actions of the game
from `Controls.getActions()`, to validate the file of the bindings.

## Starting a new game

Replace REQ-01 with the desired scene and its observable acceptance checks.
Record controls, update rules, save format and asset ownership here as needed.
Keep undecided items marked TO BE DEFINED. Document consequential choices
with alternatives and test evidence in docs/decisions/, a folder the first one creates.

## TO BE DEFINED

- The bitmap font, and where the player chooses the language.
- The zoom between whole ratios of the pictures: it waits for the smooth sampling of lionengine issue 1534. Until
  then, whether the wheel should stop on exact ratios only is open.
- The values of the view are those of the proof, not decided: closest zoom 64 pixels per cell of the 720 frame,
  margin of two cells past the board, speed of 22 cells per second, a notch of the wheel of 1.25.
- The switch of a relay diode stands for its soldering and its destruction, until the player builds and fights: whether
  a relay can still be switched by hand then is open.
- Whether the power needs the traces, as it does here, or only the field of another powered component; and whether a
  diode lets the power through one way only.
- The values of a unit are not decided: speed of 5 cells per second, 4 seconds of charge won per second in a field. The
  traces are not faster roads yet (P-04), and a unit draws no current yet (REQ-12).
- The dormant units cannot be salvaged yet (REQ-22), and the units do not defend themselves: there is no fight.
- The button that orders by touch is the one that selects, so a unit cannot be sent closer than 1.4 cells to another
  unit, or within half a cell of a relay, with a finger.
- The editor has no schema, preview or reader for the formats `game.board`, `game.parts` and `game.themes`: it checks
  them as JSON only.
- The themes are those of the proof, not decided: green, blue, red, black and purple. The chosen theme is not saved,
  the button of the themes is a bare square of color until the game has its menus, and whether a theme belongs to the
  player, to a board or to a side of a match is open.
- The small soldered components of the decor block nothing, so a unit walks over them: whether the decor stays flat,
  or blocks as a component does, is open.
- Each theme adds the pictures of every board to the packages (about 0.7 MB per theme for a board of 48 by 32 cells):
  whether the game tints one set of pictures instead waits for what a theme must change.
- The level format, and the playtest hook on a level instead of the initial
  scene.
