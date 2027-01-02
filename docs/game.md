# Voltage Damper game design

## REQ-01 Initial scene

The first frame shows the title: the name of the game and its menu over a lit board where two computers play against each
other, the view going over it slowly. See [Menus and settings](#menus-and-settings). A match then shows the board under its
zooming view, with pulses of current running on its traces, the field of power of each player, two Solderers and a Smelter on
each side, and the interface over it: the two counters of copper and current, the map of the board with the components and
the units of both sides and the frame of the view, the gauge of the zoom, the button of the menu, the one that selects
the army and the one of the mode of the Smelters. The player selects units, orders them, builds components, extracts copper, makes units and fights: see
[No power, no control](#no-power-no-control), [Copper, building and current](#copper-building-and-current),
[Overload, fuses and reset](#overload-fuses-and-reset) and [Combat](#combat). The other side is played by the
[computer](#computer-opponent). The match ends with the last Transformer of a player. All of it is heard: see
[Music and sounds](#music-and-sounds). On desktop the title has a row that quits; elsewhere the system controls exit.
Desktop covers the primary display at its current mode. Android, in landscape, fills the
activity window, hides system bars and resumes after backgrounding. iOS fills its
window, in landscape, and resumes the same way. A web page is filled by the frame.
The game never requests a video mode switch. The desktop window title is the
localized game title. The state lives in
[FirstScene](../game/src/main/java/com/b3dgs/voltagedamper/scene/FirstScene.java): it counts
the update steps and the simulated seconds without those of the pause, advances the pulses, the view and the match, draws
them, and starts another match after the end of one. It is the
rendering proof of REQ-36 and REQ-37 of [design.md](design.md): see [Board view](#board-view).

## Launch

[Game.java](../game/src/main/java/com/b3dgs/voltagedamper/Game.java) gives the launchers
of the engine all they need, the same on every platform:

- `Game.createOptions()`, the `LaunchOptions`: the title of the strings in the
  language of the system, the display request (`FULL_WINDOW`), the update rate, the name of the folder of the saves
  (`voltage-damper`),
  and the resources of the game (`context.getOptions().shaders()` in a scene,
  where the renderer reads the shaders of the custom filters too).
- `Game.create(context)`, the `GameFactory`: the first scene, from the
  `GameContext`, which holds the platform, the renderer, the frame to draw
  (`getWiring().getCommands()`), the devices, the sound output and the saves. `Game.createClosable(context)`, for
  desktop, gives the title the row that quits.

The launcher opens and closes all of these, and the first scene gives the frame
the size of the surface when it is entered.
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
| `com.b3dgs.voltagedamper.scene` | The scenes: their state and the frame they draw. `FirstScene`, the board it shows with its view (`Arena`), and the match on it with its computers (`Match`) | `board`, `world`, `opponent`, `view`, `effect`, `input`, `menu`, `audio`, `save`, `strings`, the engine |
| `com.b3dgs.voltagedamper.board` | The board of a match: its file (`BoardLoader`, `StartLoader`, `Board`, `Footprint`, `Trace`, `Placement`, `Source`, `UnitStart`, its humid and lit zones, `Ambience` and `Zone`, and the two sides of a match, `Side`) and the current that runs in it (`Pulses`). No drawing | The engine |
| `com.b3dgs.voltagedamper.climate` | The heat, the water and the light of the board, cell by cell (`Climate`). No drawing and no component | `board` |
| `com.b3dgs.voltagedamper.roster` | What the player orders (`Buildable`, all of it in `Catalog`), with the cost, the time and the current of each one: the components (`ComponentKind`), the units (`UnitKind`), the upgrades (`Upgrade`) and the overclock (`Boost`), what some of them fight with (`Weapon`) or hold (`Storage`). No drawing | `board` |
| `com.b3dgs.voltagedamper.power` | What stands on the footprints of a board and whose it is, one for the match (`Layout`), and for each player what is powered there, the sections the fuses make, the voltage and the fields where the units obey (`PowerGrid`). No drawing | `board`, `roster` |
| `com.b3dgs.voltagedamper.world` | The match on a board (`World`): its units and their charge (`Unit`), what each player has and orders (`Colony`), what both share (`Terrain`), the work of the units (`Labor`), the modes of the Smelters (`Prospector`), the fights (`Combat`, `Fight`, `Target`) and what shows of them (`Effects`), the balance of the current (`Balance`), the overloads and the reset (`Breaker`), what the capacitors hold (`Reserves`), what the climate does to the components and they to it (`Conditions`), the components being soldered (`Site`), what is being made (`Industry`, `Workshop`, `Overclock`), the ways of the units (`Router`, `Ground`), why an order is refused (`Refusal`). No drawing | `board`, `climate`, `roster`, `power`, the engine |
| `com.b3dgs.voltagedamper.opponent` | The computer that plays a side, by the orders a player has (`Opponent`): what it knows (`Survey`), its economy (`Steward`) and its attacks (`General`). No drawing | `board`, `roster`, `power`, `world` |
| `com.b3dgs.voltagedamper.view` | What the player sees of a board: the view (`BoardView`), its pictures (`BoardTextures`) in the colors of a theme (`Theme`, `Themes`), the drawing (`BoardPainter`) with its lamp (`Lamp`), its lights (`LightPainter`) and its shadows (`ShadowPainter`), the fields of power (`FieldPainter`, `FieldEdge`), the drops, the heat and the lit places (`ClimatePainter`), in the color of each side (`SideColors`), what is built and extracted (`SitePainter`), the lights of the components (`LampPainter`), the units (`UnitPainter`), what the player must know about the copper (`Hint`, `HintPainter`), the arcs and the bursts (`EffectPainter`), what the player points at (`Marks`) and the selected units (`Selection`), the end of the match (`OutcomePainter`), the interface (`Hud`), the counters (`Counters`), the button that resets (`ResetButton`, `ResetPainter`), the ring of what can be ordered (`Ring`, `RingPainter`) and the tips of the buttons (`HudButton`, `Tip`, `TipText`, `TipPainter`, `ButtonPainter`), its displays (`Display`) and its letters (`StrokeFont`), what draws the menus (`MenuPanel`), all held by `BoardScreen` | `effect`, `board`, `climate`, `roster`, `power`, `world`, `strings`, the engine |
| `com.b3dgs.voltagedamper.effect` | The shaders of the game (`Shaders`), each one for the GPU and in Java: the gloss of the lamp (`Gloss`, `Relief`), the solder that melts (`Solder`), the bloom and the surge of an overload (`Bloom`, `CpuBloom`, `Surge`) | The engine |
| `com.b3dgs.voltagedamper.input` | The actions of the player, what they do to the view (`Controls`), the orders they give (`Commander`) and the button they stay on (`Pointer`) | `roster`, `power`, `world`, `view`, the engine |
| `com.b3dgs.voltagedamper.menu` | The menus (`Menu`): their pages (`Sheet`), their rows (`Row`, `ActionRow`, `ChoiceRow`, `LevelRow`), those of the settings (`Choices`), and what they ask of the scene (`MenuHost`). No rule of a match | `audio`, `input`, `save`, `strings`, `view`, the engine |
| `com.b3dgs.voltagedamper.audio` | What the player hears (`Soundscape`): the sounds (`Speaker`, `Cue`), the music (`Music`) and what listens to a match (`Ear`). It changes nothing in the match | `board`, `roster`, `power`, `world`, `view`, `save`, the engine |
| `com.b3dgs.voltagedamper.save` | What the game keeps from a launch to the next one: the settings (`Settings`) and their file (`SettingsFile`, `SettingsCodec`) | The engine |
| `com.b3dgs.voltagedamper.strings` | The texts the player sees: `Strings` | The engine |

Add a package for each new subject with its row here; no package calls the root one. The resources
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
the one acceptance check of the first frame, version 2, named `title`:

- `aspect` (optional): the `width` and `height` ratio of the logical frame. The
  readers look for the largest centered rectangle of that aspect in the capture.
  The title gives none: its frame is the whole display.
- `regions`: one or several, each with a `name`; its place `x`, `y`, `width` and
  `height` in fractions of the frame, from the top left; and the share of its
  pixels within `tolerance` of `color` on each channel, which must be between
  `coverage` and `most`. The title has four: `not-black` (at most a tenth of the display is black), `board`
  (the green of the solder mask on three tenths of the display at least, whatever the lamp and the veil do to it), `name` (the
  amber of the name of the game) and `window` (the dark of the menu in a part of its second row that every display from
  4:3 to 21:9 has at the same place). They are in the first theme: a saved one of another color fails the check, so the
  screen test has a folder of saves of its own.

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
high: 32 by default, up to 64, down to what shows the whole board. The default view of a match looks at the Transformer of the player. A display of another height shows the same part of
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
field of power and the units over it. The pulses glow over the lights, added to the frame. `Pulses` moves one pulse per
trace in the update step, from the steps played only; a pulse
shows only on a trace where the current runs, between two powered components or from a source to one.

### Lights, shadows and shaders

All of it is for the eye only: no rule of the game reads a light drawn. The lit places of the rules are those of
[Heat, humidity and light](#heat-humidity-and-light).

- **Lights** (`LightPainter`): an ambient color and a lamp that drifts over the view (`Lamp`), then a small light for
  each window of the case, each powered light-emitting diode, large component and relay, each component that starts or tripped, each unit at
  work, each pulse, each arc where it strikes and each burst of what is lost, for both players. High components and units
  (at least 18 pixels of `rise` in `parts/parts.json`) stop the lights of the diodes, of the relays, of the units at work
  and of the bursts, with a soft border.
- **Shadows** (`ShadowPainter`): each component and unit throws a soft shadow away from the lamp, drawn from
  `parts/parts-shadow.png` and multiplied with what is under it. It is longer as the lamp is far and the component high.
  What is being soldered has a shadow as strong as the work done.
- **Shaders** (package `effect`, files in `shaders/`), each one with a version in Java for the renderer without a GPU:
  the gloss of the lamp on the relief (`Gloss`), a component being soldered, a pale ghost that molten solder fills
  (`Solder`), and a pass over the whole board (`Bloom`, `CpuBloom`): what is bright glows, the corners are
  darker, and the picture tears for 0.6 second when a section of the player trips (`Surge`). Without a GPU, the board itself has no
  gloss, only the components: the whole frame would cost too much.
- The marks and the interface are in layers above that pass and stay sharp.
- `Shaders` registers the shaders once for a scene. What a renderer refuses is left out and the board is drawn without.

A theme gives the board its colors: `themes/themes.json`, format `game.themes`, lists them (green, blue and red), the default one first,
each with the colors of its pictures (`mask`, `copper`, `silk`, and `finish`, `tin` or `gold`, for the bare metal),
of its lights (`bench`, `ambient`, `lamp`, `power` and `signal` for the pulses), of the borders of the choices
(`accent`) and of what the displays of the interface light (`display`). The board has its squares and its small map
drawn once for each theme; the normal maps and the components are the same for all. The player chooses the theme in the
menus or goes to the next one with a key, the pictures of the board loaded again. The field of power, the
units and the marks keep their colors in every theme.

The interface is made of small displays of light-emitting diodes (`Display`): cases with a dark window, numbers of seven
segments whose unlit segments stay faintly visible, bars of segments, and names printed in white. The copper, the
current, the copper left in a chip and the costs of the ring are such numbers, and the gauge of the zoom is a bar. What is
lit has the color of the theme the most opposite to the mask of the board: amber on green, yellow on blue, green on red.
`DisplayTest` holds the contrasts: 7 to 1 on the window, 3 to 1 on the mask, and hues 120 degrees apart. Red is kept
for the alerts, in every theme: a current from 90 % of the supply, copper missing for an order, an overload. A number too
large for its digits shows the largest they can: 99999 copper, 99.9 A drawn, 99 A given.

The controls are the actions of `Controls`, bound in `input/controls.json`:

| Action | Keys | Mouse | Gamepad | Touch |
|---|---|---|---|---|
| Move the view | arrows, W A S D | drag with the left or the middle button | right stick, D-pad, or the cursor pushed to an edge | drag with one finger |
| Zoom | `+` and `-` (main row or numeric pad), Page Up, Page Down | wheel, on the pointer | triggers | pinch, which also moves |
| Put the view on a place | | press or drag on the map | | press or drag on the map |
| Default view | Home | | press of the right stick | |
| Reset what an overload tripped | Space | press the button under the counters | Y | press the button under the counters |
| Next theme of colors | T | | Back | |
| Stop the match, and go on with it | P, Pause, Escape when it has nothing to close | press the button next to the gauge | Start | press the button next to the gauge, or the Back of Android |
| Point | | pointer | left stick moves a cursor | finger |
| Select a unit, with those of its kind around it when it fights | | left click | A | tap |
| Select all the units that fight | F | press the button next to the one of the menu | left shoulder | press the button next to the one of the menu |
| Change the mode of the Smelters, automatic or manual | G | press the button next to the one of the army | right shoulder | press the button next to the one of the army |
| Send a Smelter to the copper of a chip | | left click | A | tap |
| Order the selected units to go to a place, to work on a footprint or to attack an enemy | | right click, on the board or on the map | X | tap the place, the footprint or the enemy |
| Open the ring of a footprint | | left click | A | tap |
| Choose in the ring | | left click | left stick, then A | tap |
| Close the ring, or select nothing | Escape | left click elsewhere | B | tap elsewhere |
| Select nothing | | left click on the bare board | A on the bare board | |
| Read the tip of a button of the interface | hold its key, but the one of the menu | rest the pointer on it for half a second | hold its button, but the one of the menu | hold the finger on it for half a second |
| Read the tip of a choice of the ring | | pointer on it | left stick | hold the finger on it |
| Start another match, after the end of one | Space | press | A or Y | tap |
| Go through a menu | arrows, W A S D | pointer | left stick, D-pad | finger |
| Do what a row says, or take its next value | Enter, Space | left click | A | tap |
| Change a value | left, right | left click, slide on a volume | left, right | tap, slide on a volume |
| Previous page | Escape, P | its row `Back` | B, Start | its row `Back`, or the Back of Android |

A finger and the cursor reach wider than the mouse. The cursor appears in the middle of the view at the first use of
the gamepad, goes by itself to the unit or the footprint next to it once its stick is released, follows that unit, and
hides when the pointer moves. A press inside a footprint is for the footprint, even with a unit close to it.

Each button that acts has a tip, a case in the style of the displays (`TipPainter`), its letters 12 reference pixels high:

- **Buttons of the interface** (`HudButton`): the name, what it does, the key that does the same on the keyboard or on the
  gamepad, whichever is used (none for a finger), and in the color of the alerts why a press would do nothing now. `Pointer`
  finds the button, `Tip` counts its half second. While the gamepad is used, each button also shows over it, or beside it
  under the counters, the button of the gamepad that does the same.
- **Choices of the ring**: the tip of the current one always shows, with its name, what it is for, the current it gives or
  draws, the time it takes, and why it cannot be ordered now (`Refusal`: copper missing, no free Solderer, 5 orders waiting,
  nothing to speed up, too hot). A choice that cannot be ordered is darkened, and its cost is red only when the copper is
  missing.

A press held for half a second is no longer a tap: it shows the tip and acts on nothing once released, so a finger reads
before it orders. A tip stands under what it is about, or over it without the room. A new button takes a value of `HudButton`, its
texts `button.<name>` and `tip.<name>` in every language, its action in `Pointer` and its place in `Hud`.

## No power, no control

The rule of REQ-20 to REQ-22 of [design.md](design.md), in `PowerGrid`, `World` and `Unit`, which change only in the
update step and by the orders of the players. Each of the two players has a grid and a field of its own: the rule is the same for
both, and "the player" below is either of them. What stands on the board at the start is a part of the device itself, but the
Transformer of each player.

- **Power.** A Transformer of the player joined to a source by a trace is powered. The power goes on along the traces,
  whatever their way, through every component in place, the player's or the device's, and stops at an empty footprint and at a component of the
  enemy. Both powers can go through the same part of the device.
- **Field.** A powered Transformer gives a field of 15 cells around it, a powered relay diode one of 5. The field of the
  player is all of them together: a line of current runs along its edge, in the color of its side, cyan for the player and magenta
  for the opponent, and the board is darker out of the one of the player. A component
  of the device gives no field. A powered relay diode shows a blue light.
- **Order.** A unit obeys only in the field. It goes at 5 cells per second by the shortest way along 8 directions, around
  the footprints, empty or not, to the free cell nearest to the place, where no other unit stands or goes. The place can be out of
  the field: its mark is then amber. An order the unit does not obey shows a red cross.
- **Out of the field.** A unit ends its order, then holds for what is left of its charge, 20 seconds when full, its gauge
  over it. At the end of the charge it goes dormant where it is, its order lost.
- **Covered again.** In a field again, the unit obeys at once, dormant or not, and wins 4 seconds of charge each second.

## Copper, building and current

The rules of REQ-03, REQ-05 and REQ-12 to REQ-16 of [design.md](design.md) that the game has, in `World`, with the
values of `ComponentKind` and `UnitKind`, the one place of each. Each player starts with 300 copper.

| Component | Footprint | Copper | Time (s) | Current (A) |
|---|---|---|---|---|
| Transformer | Large, joined to a source | 700 | 10 | gives 12 |
| Relay diode | Small, linked | 50 | 3 | draws 0.2 |
| Fuse | Small, linked | 50 | 3 | |
| Microprocessor | Large, linked | 600 | 8 | draws 2 while it makes a unit |
| Spark gap | Medium, linked | 250 | 6 | draws 2 while it arcs |

The ten others are in [Heat, humidity and light](#heat-humidity-and-light), all of them linked.

| Unit | Copper | Time (s) | Current (A) |
|---|---|---|---|
| Solderer | 100 | 4 | draws 0.4, a quarter of it at rest |
| Smelter | 125 | 5 | draws 0.4, a quarter of it at rest |
| Static | 150 | 5 | draws 0.6, a quarter of it at rest |
| Arc Caster | 200 | 6 | draws 0.8, a quarter of it at rest |

- **Copper.** A microcontroller of the device holds copper, 16000 each on the board `radio`, written on it under the
  name of the copper. A press of one sends the selected Smelter, otherwise the nearest one that obeys and has no work,
  and selects it; the order of a selected Smelter does the same. It goes beside the chip, in the field of power if there is
  a free place there, and extracts 4 copper every half second, straight into the stock, in a field of power only, until
  none is left. Several Smelters can work on the same one, those of both players too: each press sends one more.
- **Modes of the Smelters** (`Prospector`), one for all those of the player, written on their button. In the automatic mode, the one
  of a first launch, a Smelter that waits in the field goes by itself to the chip with copper that has the
  shortest way and a free place beside it in the field, looked for every half second, then to the next one when none is left.
  It never leaves the field for copper, nor melts an enemy without an order. One that the player sends to a place stays there
  until its next order, or until the automatic mode is chosen again. A press of a chip sends one that waits first, then one
  that found its work by itself; once sent, it stays at this chip until it is empty. In the manual mode each Smelter waits
  for an order, and the change to it leaves each at its work. The next match and the next launch keep the mode. The computer gives its
  orders in the manual mode.
- **Signs of the copper.** Copper-colored corners show the chips a Smelter can work on in the field. They beat while a
  Smelter is selected, and until the player has extracted copper once. Drops of copper go from the chip to each Smelter at
  work, and the copper extracted per second shows next to the name of the copper in the counters.
- **Hints.** A text over the chip (`HintPainter`) says how to extract until the player has sent a Smelter for the first time
  of the match, why a press sends none (the chip is out of the field, or no Smelter is free), and why a Smelter that
  waits beside it out of the field does not work.
- **Where to build.** A component takes an empty footprint of its size that a trace joins to a powered component, or to a
  source for a Transformer. These footprints show blue corners, brighter while a Solderer is selected. The footprint can
  be out of the field: the Solderer then works on its charge.
- **Ring.** A press of such a footprint opens a ring around it with the components it takes, their picture, their name
  and their cost, red when the copper is missing. A press of a powered Microprocessor of the player opens the one of the
  units, and of a powered Chipset the one of its upgrades. The ring has the same size on the frame at every zoom, wider from five
  choices on, and stays inside it. A line under it says what the current choice is for, and a circle shows its reach on
  the board.
- **Building.** The component is paid when it is chosen. The selected Solderer goes, otherwise the nearest one that obeys
  and has no work. It solders beside the footprint, a gauge over it, and the component works once soldered. Several
  Solderers go as many times faster. A component no Solderer has begun is given up, and its copper given back, when
  none goes to it any more; one that was begun waits for a Solderer ordered on it.
- **Units.** A Microprocessor makes up to 5 units ordered in advance, one after the other, each paid when ordered. It
  waits without power. A unit comes out along it, in the field of power if there is a place there.
- **Current.** The display shows the current drawn against the one the powered Transformers give, with a bar of ten
  segments: from 90 % its last one lights, and the current is red. A unit in the field draws from the component whose field feeds it, the nearest one; a unit out of the field
  draws nothing, it lives on its charge.

Copper and milliamperes are counted in whole numbers, so that every system counts the same.

## Heat, humidity and light

The rules of REQ-04 and REQ-11 and the proposals P-05, P-11, P-14, P-15, P-22 to P-24 and P-33 of [design.md](design.md), in
`Climate`, `Conditions`, `Reserves`, `Overclock` and `PowerGrid`, whose constants hold the values. The climate has one
temperature and one quantity of water for each cell, and changes every quarter of a second of the simulation.

| Component | Footprint | Copper | Time (s) | Current (A) | Life | What it does |
|---|---|---|---|---|---|---|
| Resistor | Small | 250 | 4 | draws 2.5 | 250 | Heats 2 cells around it, which dries them; stops the short circuits within 5 cells |
| Thermistor | Small | 100 | 3 | draws 0.2 | 150 | Shows the temperatures within 5 cells, the highest one in a number |
| LED | Small | 75 | 3 | draws 0.2 | 100 | Lights 4 cells around it |
| Crystal | Small | 150 | 3 | draws 0.5 | 150 | An overclock within 5 cells gives three times the speed instead of two |
| Thermopile | Medium | 300 | 6 | gives up to 2 | 400 | Turns the heat within 3 cells into current, and takes a part of it away |
| Transistor | Medium | 200 | 5 | draws 0.5 | 200 | Gives their whole voltage back to the components within 5 cells |
| Capacitor | Medium | 350 | 5 | gives up to 3 | 250 | Covers a lack of current for a second |
| Supercapacitor | Medium | 400 | 6 | gives up to 5 | 300 | Covers a lack of current for 5 seconds |
| Coil | Medium | 500 | 8 | draws 3 | 500 | Takes a third of the damage of the enemy arcs away within 8 cells |
| Chipset | Large | 500 | 8 | draws 1.5 while it researches | 800 | Researches the photocells: 300 copper, 20 s |

- **Heat.** The board is at 25 degrees. A powered component heats its cells, more when it is overclocked; an arc heats the
  place it strikes, and an overload every component that trips. The heat spreads to the cells around and leaves the
  board little by little.
- **Hot places.** From 60 degrees, a component loses life, the faster the hotter, and always keeps its last tenth. A
  Resistor, a Thermistor and a Thermopile withstand the heat. A unit goes at 60 % of its speed there.
- **Thermopile.** It gives current from 35 degrees on, more as the hottest cell around it is hotter, 2 A at most.
- **Humid zones.** The board `radio` has two, shown by drops of water. A component on a humid footprint has a voltage a
  quarter lower, and one without power loses a fifth of its life in 100 seconds there, but its last tenth. From 32
  degrees the place dries; cold again, its water comes back.
- **Short circuit.** An arc that strikes a component on a humid footprint does half of its damage to those of the same player
  on humid footprints within 4 cells, unless a Resistor is near the first one.
- **Voltage.** It is whole up to 20 cells of trace from the nearest Transformer, then falls by 1 % for each cell, down to 60 %.
  It multiplies the radius of a field and the speed of a Microprocessor or of a Chipset. The light of a relay diode shows it.
- **Reserves.** A capacitor fills with the current left over. When the load is over the supply, those of the same circuit
  give what is missing, if they can give all of it: nothing trips until they are empty. A gauge on each one shows
  what it holds.
- **Overclock.** The last choice of the ring of a Microprocessor or of a Chipset at work makes it twice as fast for 5 seconds,
  for twice its current and four times its heat. It must then wait 10 seconds.
- **Lit places.** The board `radio` has two, under windows of the case, and each powered LED makes one, the device's too. Once a
  Chipset has researched the photocells, the units of its player charge there without a field, and do not go dormant. They
  still obey only in a field. The player then sees the lit places glow.

What is seen of it: the drops, an orange glow from 48 degrees on, and around a powered Thermistor every temperature from blue to
red.

## Overload, fuses and reset

The rules of REQ-13, REQ-17 and REQ-18 of [design.md](design.md), in `PowerGrid`, `Balance` and `Breaker`, whose
constants hold the values.

- **Sections.** A fuse, the player's or the device's, carries the power and ends a section: a section is all that the
  traces join without going through a fuse. A fuse that another way goes around splits nothing. A fuse that splits the
  grid shows a blue light, which turns amber and beats from 90 % of load. On the board `radio` the fuse `F5` of the
  device is the only way from the Transformer to the middle at the start; a relay diode on `D1`, `D2` or `R8` goes
  around it, and a fuse there does not.
- **Overload.** All that the power joins, through the fuses too, shares the supply of its Transformers and of its
  Thermopiles. As soon as the load is over it and the capacitors cannot cover it, one section trips: the one that draws the most among those without a Transformer, otherwise the one
  of a Transformer that draws the most. If the load is still over the supply, another one trips at the next step. So
  without a fuse the whole grid trips.
- **Dark.** A section that tripped carries no power, gives no field and no current, and neither does what it fed. Its
  components of the player lose a tenth of their life, and always keep a tenth of it: an overload alone destroys
  nothing. The life left shows as a gauge under the component. Its Microprocessors forget the units they had to make,
  whose copper is given back. Tripped components and the blown fuse show a red light.
- **Reset.** A button under the counters shows the 8 seconds of the dark, then the reset, which waits for the player.
  One press arms again everything that was in the dark for long enough.
- **Restart.** The Transformers and the parts of the device work at once. The components that draw current and that the
  power reaches again start one after the other, every half second, in the order they were built, with an amber light.
  Each one draws twice its current for this half second, a Microprocessor even with nothing to make, so a grid too
  loaded trips again: the units that stand still draw less.

## Combat

The rules of REQ-02 and REQ-22 of [design.md](design.md), in `Combat` and `Labor`, with the values of `UnitKind` and
`ComponentKind`.

| Fights | Life | Range (cells) | Damage | Every (s) |
|---|---|---|---|---|
| Static | 70 | 1.6 | 2 to 5 | 0.4 |
| Arc Caster | 75 | 5 | 4 to 8 | 1 |
| Spark gap | 400 | 6 | 8 to 14 | 0.8 |

The others do not fight: Solderer 50 of life, Smelter 55, relay diode 200, fuse 100, Microprocessor 900, Transformer 3000, and
the ten components of [Heat, humidity and light](#heat-humidity-and-light).

- **Arc.** A unit that fights arcs by itself at the enemy in its range, on its way too: the one it goes for, otherwise the
  nearest unit, otherwise the nearest component. An arc always hits. The damage is drawn by the seeded generator of the match.
  The arcs of a step are all counted before what has no life left is taken away, so two units can destroy each other.
- **Guard.** A unit that stands still goes for an enemy up to 7 cells from its place, and comes back when there is none left. It does
  it on its charge too, out of the field.
- **Attack.** Ordered on an enemy, a unit follows it until it is in range, then arcs until it is destroyed. The order holds out of
  the field, as any other, until the charge ends. Without power there, an attack lasts what the charge lasts.
- **Spark gap.** It arcs at the nearest enemy in its range while it has power, and draws its current only then: a defense is a load
  on the grid, and an attack on it can trip a section.
- **Lost.** A destroyed component leaves its footprint empty, for either player, and its power and its field go with it. A component
  being soldered can be destroyed too, its copper lost. A component of the device cannot be attacked.
- **Salvage.** A dormant unit does not fight and is left alone by the units that fight. A Smelter ordered on a dormant enemy
  melts it in 3 seconds, in a field of power, for half of its copper.
- **End.** A player without any Transformer left loses, and the match stops there. A band shows the victory or the defeat. A press
  after a second and a half starts another match, with the next seed.

Every unit stands on a disc in the color of its side, every component of a player has the color of its side around it,
and the life shows as a gauge once it is hurt. The map shows both sides.

## Computer opponent

REQ-40 of [design.md](design.md), in `Opponent`: it gives the orders a player has, through the same `Colony`, with the same copper,
current and fields, and no other advantage than to see the whole board. It thinks every half second of the simulation, so that the
same seed gives the same match on every system.

- **Economy.** It solders a Microprocessor first, then makes up to two Smelters for each microcontroller in its field and two Solderers,
  and units that fight, one Arc Caster for two Statics. Its relay diodes go where they reach copper, until it has two
  microcontrollers, or dormant units of its own. It solders two spark gaps, 8 cells from its Transformer at least, once it has three units that fight. With
  1400 copper it solders a Chipset and researches the photocells.
- **Current.** It makes no unit when all it has, working at once, would draw more than 110 % of its supply. So it seldom trips.
  When it can make nothing more for lack of current, it solders a Thermopile near its Transformer. It presses the reset as soon as
  it can. It solders none of the other components and overclocks nothing.
- **Fights.** Its units wait in front of its Transformer, and go for the enemy units that enter its field. An attack leaves with four
  units, the next ones with two more each time, up to fourteen, or with those there are when no more can come. One goes for the
  component of the player nearest to its Transformer, the next one for the Transformer.
- **Growth.** When it can draw no more current and a free footprint stands on a live source within 25 cells of its home, as on the
  board `console`, it solders a second Transformer there.
- **Length.** Two computers against each other on the board `radio`, over 144 seeds, end all matches but three, in 12 minutes on
  average (7 to 18 for the first 48 seeds). The side of the player wins six out of ten of them: see
  [TO BE DEFINED](#to-be-defined). On the board `console`, over 24 seeds, they end all but one, in 13 minutes on average
  (11 to 17), with up to 128 units. A player who gives no order loses in a little more than 3 minutes. `OpponentTest` plays a
  whole match twice and compares them.

## Menus and settings

`Menu`, in `lionengine-ui`, whose rows the game draws itself with the displays of the interface (`MenuPanel`).

- **Title**: play, options, and quit on desktop. Two computers play under it on the board of the settings, without sounds;
  another match follows the last one.
- **New match**: the board, the colors, start. The board under the menu is the one chosen.
- **Options**, from the title and from the pause: the volumes of the music and of the sounds, from 0 to 10, the language, the
  colors, and the effects over the whole screen (the bloom and the surge), for a slow device or for eyes they disturb.
- **Pause**: resume, options, restart, main menu. The match, its pulses and its lights stop; its sounds stop too, and the music is
  muffled.

Each change is applied and saved at once in `settings.json` (format `game.settings`), in the folder of the saves of the
system: the board, the theme, the language, both volumes, the effects and the mode of the Smelters. The language is the one of the system until the
player chooses one. A missing or unreadable file gives the defaults, a wrong member its own default (`SettingsFileTest`). A
match is not saved.

## Music and sounds

P-56 of [design.md](design.md), in `Soundscape`. All of it is written by a script without any recording: see [Assets](#assets).

- **Music.** Three layers of the same tempo, 120 beats per minute in E minor, play together without end (`Music`): `ambient` (pads, the buzz of the
  mains, sparks), always heard; `drive` (bass and drums), which rises with the share of the supply in use and with the
  fights; `fight` (lead, chords and snare), which rises with the arcs and is forgotten 7 seconds after the last ones.
- **Grid.** A hum grows with the load. The load sounds an alert at 90 % of the supply, then again only once it went under
  75 %. An overload and the reset have a sound each.
- **Components and units.** Each of the fifteen components and of the four units has its own sound, heard when it is finished or made,
  by either player, and when the player selects it or opens its ring. Each of the three that fight has its own arc.
- **Work, losses, orders.** The soldering, the extraction and the melting of a dormant unit repeat while the nearest unit at
  work of each kind does it. The loss of a unit and of a component, an order, a refused order, the victory and the defeat have theirs.
- **Places.** What happens on the board is heard from the center of the view: on its side, full within the view, and silent from
  two widths of the view away. Two arcs at most start in a step.

`Ear` compares the match with its last step and changes nothing in it: a match with sound is the one without
(`SoundscapeTest`). A browser starts the sound at the first key or press.

## Strings

One strings file per language (`en`, `fr`, `es`, `de`, `pt`, `it`) in
`game/src/main/resources/<package path>/strings/`, format `lionengine.strings`,
loaded by `Strings.load` with the engine `StringTableLoader` from the class
path, or from the files of the web page. English is the reference and the fallback. `StringsTest`
checks identical keys and placeholders with `StringTable.findProblems`, both ways,
and that the font has every character. The engine ships no font. The one of the game, `StrokeFont`, is the lettering of
the silkscreen of the boards: each letter is a few lines, in `fonts/silk.json` (format `game.font`), drawn by the shapes
of the engine at any height, sharp on every display, where a `BitmapFont` grows by whole steps only. It has capitals
only, which the small letters take too, the digits, the accents of these languages and a few signs: a text with another
character adds it to `GLYPHS` of the script of the boards.

## Assets

Every file under `game/src/main/resources` (and `desktop/src/main/resources` or
`android/src/main/assets` once they exist) has an entry in the `provenance.json`
of its folder: author, source, SPDX license and tools. Unlike the engine's
folder-wide `lionengine.provenance`, entries are per file (format
`game.provenance`), so a missing or unused entry is visible.
[check-assets.py](../scripts/check-assets.py) checks the entries, lowercase
hyphenated names and size limits per type, then validates the data files with
the editor; build it first with `mvn -q -DskipTests package`.
The pictures of the boards, of the components, of the glow, of the drops and of the noise of the solder are written by
[generate-board.py](../game/src/assets/generate-board.py) (Python with Pillow) from the sources of the boards,
`game/src/assets/boards/<name>.json`, the one file of a board written by hand: its size in cells, its
footprints (`small` 2 by 1, `medium` 2 by 2, `large` 4 by 4, `turned` a quarter turn), its traces, the components
in place, with the `side` of its player (`player` or `opponent`, none for a part of the device) and the `copper` it holds, and, when it has some, its sources of power
and the units in place, each with its `side` too, and its `humid` and `lit` zones, each with its center `x`, `y` and its
`radius`. Both boards are the same for both players, turned by half a turn around
their center: `BoardTest` checks it. `radio`, a pocket radio, has 48 by 32 cells and one source for each player. `console`, a
handheld console and the board of a first launch, has 80 by 48 cells, nine microcontrollers and two sources for each player, the
second one free. A source also holds what only the
pictures need: `nets`, each a trace the script routes between two points around the footprints and the other traces,
`turned`, to add each of them a second time after half a turn of the board,
`decor` (labels, vias, test points, mounting holes, rows of pins and small soldered components, which block nothing),
and `fill`, the seed and the density of the decor the script scatters over the free places. The script writes the
board file the game reads, `boards/<name>.json`, format `game.board`, with the routed traces and without the decor,
and draws each board at 64 pixels per cell in squares of 16 cells, once for each theme of `themes/themes.json`
(`boards/<name>-<theme>-<column>-<row>.png`), with one normal map for all of them, its small map at 4
pixels per cell for each theme, and the sheet of the components and of the units with its normal map, its shadows and
`parts/parts.json` (format `game.parts`),
the place and the height of each one, and the letters of the silkscreen. Run it after a change of a source, of a theme or of a drawing; `--check` compares with the committed
files, `--preview <folder>` writes each board whole with its components, and
[test_generate_board.py](../scripts/test_generate_board.py) checks it against the committed files and the sizes the
game reads. The sounds and the music are written by
[generate-sounds.py](../game/src/assets/generate-sounds.py) (Python alone) from oscillators, filters and fixed seeds, the same bytes
on every system, as WAV files of 16 bits at 22050 Hz with one channel: about 4 MB in all. `--check` compares with the committed
files, and [test_generate_sounds.py](../scripts/test_generate_sounds.py) checks that each component, unit and sound of the
game has its file. The icons of the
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

- The zoom between whole ratios of the pictures: it waits for the smooth sampling of lionengine issue 1534. Until
  then, whether the wheel should stop on exact ratios only is open.
- The values of the view are those of the proof, not decided: closest zoom 64 pixels per cell of the 720 frame,
  margin of two cells past the board, speed of 22 cells per second, a notch of the wheel of 1.25.
- The strength of the lights, of the shadows, of the bloom and of the surge is a first setting. The options turn the
  bloom and the surge off together, and nothing else.
- The player cannot take a component away, nor get copper back for one.
- The numbers the design does not give are those of a start of the balancing: 300 copper at the start, 16000 in a
  microcontroller, 8 copper per second for a Smelter, the times of each component and unit within those of P-01, a
  quarter of the current at rest, 5 units in advance.
- The currents are not those of the first design, where one Transformer feeds about a hundred units at work: a
  Transformer gives 12 A instead of 15, a unit draws 0.4 to 0.8 A instead of 0.1 to 0.2, a relay diode 0.2 A instead of 0.1. One
  Transformer then feeds one Microprocessor at work, five relay diodes and about fifteen units at work. The board `radio` has one
  source for each player, the board `console` two.
- The overload: which section trips (the one behind a fuse that draws the most, or the one where the load rose last),
  a reset that waits for the player instead of one that can be ordered during the dark, a tenth of life lost and never
  the last one, the orders of a Microprocessor given up, and half a second for each start.
- The order of the restart is the one the components were built in: the player cannot set another one yet (REQ-18).
- One mode for all the Smelters of the player, automatic at the start: whether each Smelter has its own is open, and so is the
  melting of dormant enemies in the automatic mode.
- Nothing repairs a component or a unit yet.
- The fights: the values of each weapon, the 3000 of life of a Transformer (1200 in the first design, which ended the matches in half
  the time), the 7 cells of the guard, arcs that always hit, and a unit that fights chosen by its distance only.
- The first attack of the computer comes after about a minute and a half, which can be early for a first match: one level of
  difficulty only. It neither withdraws units nor hides what it sees.
- Sight (Q-05): both sides see the whole board.
- The victory is the first half of P-02 only: holding most of the sources does not win, even on the board `console`, which has four. Both Transformers destroyed at the same step give the match to the player.
- A match can last without end when neither side has copper nor units left: it happens in about two matches of two computers
  out of a hundred.
- Two computers do not win as often on each side of the board `radio`, which is the same for both: 84 matches out of 141 go to the side
  of the player. The same happens on the board `console` (20 out of 23). The order in which the computers think is not the cause, which
  is not known.
- The heat, the humidity and the light: every value of their tables and lists, which are a first setting made with two computers.
  The Resistor draws 2.5 A (1 A in the first design, too little to be felt), the LED lights 4 cells (6 in the
  first design, which lit half of the board with the diodes of the device).
- Interference (the role of the Coil in the first design) is read here as the arcs of the enemy. The Coil does nothing else.
- The capacitors cover the whole circuit, not only their own section.
- The overclock has its place in the ring only, no key of its own, and can be ordered only while something is made.
- The photocells are the only upgrade of the Chipset.
- P-14 is built for the corrosion only: a component without power is not weaker.
- The lit places give no sight, since both sides see the whole board (Q-05), and the Macro Electron, a scout, waits for the same
  question.
- The tips: the half second before one shows, and whether the player can turn them off. The names of the keys in them are those
  of the engine, in English (`SPACE`, `BACK`) in every language.
- The seeds of the matches are the same at each start of the game: the first match is always the same for the same orders.
- The load by section (REQ-16) is not written: the counter shows the whole grid, its bar where it is the nearest to an
  overload.
- The components of the device draw nothing from the player, whose power goes through them. As they already join most of
  the board, nearly every empty footprint is linked from the start: what holds the player back is the field and the
  charge of a Solderer, not the traces.
- Whether a footprint out of the field
  can be built on, and whether extracted copper must be carried instead of counted at once, are open.
- Whether the power needs the traces, as it does here, or only the field of another powered component; and whether a
  diode lets the power through one way only.
- The values of a unit are not decided: speed of 5 cells per second, 4 seconds of charge won per second in a field. The
  traces are not faster roads yet (P-04).
- The button that orders by touch is the one that selects, so a unit cannot be sent closer than 1.4 cells to another
  unit, or within half a cell of a footprint that opens a ring, with a finger.
- The editor has no schema, preview or reader for the formats `game.board`, `game.parts`,
  `game.font` and `game.themes`: it checks
  them as JSON only.
- The theme belongs to the player, for every board. Whether a board or a side of a match has its own is open.
- The board `console`: its size, its second source, the place of its microcontrollers, and being the one of a first launch.
- The pause stops the match of one player (the recommendation of Q-06). What it does in a match of several is open.
- The actions cannot be bound to other keys in the options.
- The music and the sounds were made and measured without being listened to by a person: their character, their levels and the default
  volumes (7 and 8) wait for an ear. Far fights are heard by both sides, as they are seen.
- The small soldered components of the decor block nothing, so a unit walks over them: whether the decor stays flat,
  or blocks as a component does, is open.
- Each theme adds the pictures of every board to the packages (about 0.7 MB per theme for a board of 48 by 32 cells, 2 MB for one of 80 by 48):
  whether the game tints one set of pictures instead waits for what a theme must change.
- The board `console` takes about 150 MB of memory on Android, most of it its pictures, so the manifest asks for the large heap. Whether
  older phones get smaller pictures is open.
- The level format, and the playtest hook on a level instead of the initial
  scene.
