# Voltage Damper: what the game is

A fast real-time strategy game on a printed circuit board seen in macro. This page says what the game must be.
[game.md](game.md) says how the current build works.

Each statement has one of three states, so that a suggestion is never taken for a decision:

| State | Identifier | Meaning |
|---|---|---|
| Decided | `REQ-` | The owner asked for it. Follow it |
| Proposed | `P-` | A suggestion the owner has not confirmed. Build it so that it is easy to change |
| Open | `Q-` | Nobody has decided. Do not choose silently: the recommendation is only a suggestion |

When the owner settles a proposal or a question, it becomes a requirement here in the same pull request, and its old
line goes.

## The game in short

The player solders a colony of electronic components onto a live circuit board, diverts its power sources and fights
for control of the circuit. Units obey only inside the field of a powered component: no power, no control.

## Decided

### The world

- **REQ-01 Circuit board.** The game takes place on a printed circuit board, in an electronic universe. The player
  settles a colony made of electronic components.
- **REQ-02 Components are buildings.** Each component has its own characteristic and plays the part of a building of a
  classic real-time strategy game: production of units, storage, defense of an area. Units move over the board.
- **REQ-03 Built on the traces.** A component can be built only where it is linked to the circuit. The density of the
  traces limits how heavy a component can be: a light one needs a few traces, a heavy one a connection of many.
- **REQ-04 A board that changes.** The board has a default state that the activity of the players changes: light,
  humidity and Joule heating are part of the terrain.
- **REQ-05 Footprints.** The build sites are the footprints of the board, its solder pads, on a grid of cells, in
  three sizes: small, medium and large. It is REQ-03 made visible: nothing is placed freely along the traces, and one
  press builds with a stick or a finger.

### Power

- **REQ-10 Diverted energy.** The economy rests on voltage, current and metals. The goal is to divert the electrical
  sources of the board and take their energy.
- **REQ-11 Production at the instant.** Electricity is not a stock: only the production of the moment counts.
  Dedicated components store a little energy for a short time, to cover a sudden lack.
- **REQ-12 Continuous consumption.** A component draws energy all the time it works. A unit draws energy when it moves
  or acts, and less at rest. Moving many units needs the capacity for it.
- **REQ-13 Overcurrent.** A demand higher than the capacity puts the grid out of service for a time, and damages the
  components of the area.
- **REQ-14 Metals.** Metals pay for components and units. They are extracted from the microcontrollers of the board.
- **REQ-15 Builder.** A component is built by a builder unit, which needs metals and energy to do it.
- **REQ-16 One stock, one balance.** The player watches two counters only: copper (the stock) and current (supply
  against load, by section of the grid). Voltage, heat and light are layers of the board, read on it.
- **REQ-17 Sections and fuses.** A fuse splits the grid into sections. An overcurrent trips the section behind the
  nearest fuse; without a fuse it trips the whole grid (REQ-13).
- **REQ-18 Trip and reset.** One reset re-arms a tripped section, and its components restart in stages, one after
  another. No structure is reactivated by hand, as the first design had it. The values are proposed: a warning from
  90 % of load, 8 seconds in the dark with light damage and no control field, a restart in the order the player set,
  each component with an inrush peak of twice its draw, so that too many at once trip the section again.

### Control

- **REQ-20 No power, no control.** A unit cannot be controlled outside a field of power, which a powered component
  gives in a limited area. To move through the board, the player builds relays and defends them.
- **REQ-21 Still owned.** A unit that is out of every field still belongs to its player: a relay destroyed takes the
  control away, not the units.
- **REQ-22 Floating, dormant, salvage.** A unit out of the field ends its order, then holds and defends itself on
  its own charge for a while, then goes dormant until a field covers it again. An enemy can salvage a dormant unit.
  The values are proposed: about 20 seconds of activity on the charge, half the copper of the unit to the Smelter
  that melts it.

### Feel and platforms

- **REQ-30 Fast and energetic.** The gameplay is fast and energetic.
- **REQ-31 Macro look.** A nice visual: a macro rendering of the board and of its components.
- **REQ-32 Every device.** Not only mouse and keyboard: the game is played as any other game made with the current
  LionEngine, with a gamepad, in a web page, on a phone.
- **REQ-33 Starter.** The project is built from the game starter of LionEngine, in Java with LionEngine.
- **REQ-34 Landscape.** A phone plays in landscape only. The iOS application is kept compiling and is not a target
  of the first version.
- **REQ-35 Match length.** A match lasts 8 to 15 minutes.
- **REQ-36 Frame.** The interface and the default view are those of a logical frame 720 high, 1280 wide on a 16:9
  display, and from 960 to 1680 wide on others. The board is drawn at the resolution of the display through a zooming
  camera, never as a 720p picture enlarged, from art at twice the reference scale: a cell of the board is 32 logical
  pixels at the default zoom, drawn from art at 64. A prototype confirms it before art is made in volume. A zoom
  that is not a whole ratio of the art needs a smooth sampling of the textures, asked of the engine
  ([lionengine 1534](https://github.com/b3dgs/lionengine/issues/1534)): the engine samples to the nearest texel. The
  default zoom is proposed: about 22 cells high with a mouse or a gamepad, about 15 on a touch screen, with the same
  limits of zoom for all.
- **REQ-37 Generated art, seen from above.** Every image is generated by deterministic scripts kept in the
  repository. The board is seen from straight above, with relief under the lights: components have normal maps,
  under a key light that drifts and the lights of play.
- **REQ-39 Light and shadow.** The board has effects of light and shadow that use what the engine offers to its
  fullest, and extra effects made with shaders, each one with a version for the renderer without a GPU.

- **REQ-38 An interface of small displays.** The interface looks like micro-electronics: small displays of light-emitting
  diodes, numbers of seven segments in a dark case, in the color with the best contrast against the color of the
  board.

### Opponents

- **REQ-40 Computer opponent.** The first opponent is a computer player, on the same rules as the player.
- **REQ-41 Multiplayer stays possible.** There is no multiplayer in the first version. The simulation is
  deterministic from its first line, so that it stays possible.

## Proposed

### Match

- **P-01 Build times.** A component is soldered in 3 to 10 seconds, a unit made in 3 to 8.
- **P-02 Victory.** Destroy every enemy Transformer, or hold most of the power sources of the board for 60 seconds.
- **P-03 Start.** One Transformer on a source, two Solderers and one Smelter.
- **P-04 Traces are roads.** A unit moves twice as fast along a trace as across bare board.
- **P-05 Overclock.** A producing component can run at double speed for a few seconds, for more current and heat.

### Economy

- **P-11 Voltage is local.** Voltage falls with the length of trace to a Transformer. It sets the radius of the
  control fields and the speed of production. A transistor restores it around itself.
- **P-14 Cold components.** A component without power is inactive and weaker, and corrodes slowly only in a humid
  zone. The first design had it lose life until it destroyed itself.
- **P-15 Smoothing.** A capacitor absorbs the inrush peaks of its section. A supercapacitor holds a few seconds of
  supply.

### The board

- **P-21 Sources.** The power sources are the live rails of the device: a battery contact, a regulator output, a
  connector. A Transformer soldered on one diverts it.
- **P-22 Humid zones.** Smaller fields, lower voltage, and damage that can spread as a short circuit. Heat dries them.
- **P-23 Lit zones.** They recharge the units fitted with photocells and give sight.
- **P-24 Hot zones.** Made by play. Past a threshold, components lose life and units slow down.
- **P-25 Obstacles.** The tall parts of the device block the way and the sight.
- **P-26 Boards.** Each map is the board of a device: a pocket radio (small, 2 players), a handheld console (medium),
  a router (large, 4 players).

### Control field

- **P-31 Visible field.** The field is drawn on the board as a ring in the color of its player.
- **P-32 Free scout.** The Macro Electron needs no field: it rides the traces on the power of the circuit.
- **P-33 Photocells.** An upgrade of the chipset: a unit recharges in a lit zone.

### Roster

Costs, life and radius are those of the first design, as a start of the balancing. Current is supplied (+) or drawn
(-). The currents of the Transformer, the relay diode, the Microprocessor, the spark gap and the units are those of the game, set so
that an overload happens in a match, and the life of the Transformer is the one that gives the matches of REQ-35; the others are
those of the first design, to set on the same scale when they come.

| Component | Footprint | Role | Copper | Current (A) | Life | Radius |
|---|---|---|---|---|---|---|
| Transformer | Large, on a source | Diverts a source and feeds the grid | 700 | +12 | 3000 | 15 |
| Thermopile | Medium | Turns the heat around it into current | 300 | 0 to +2 | 400 | 10 |
| Relay diode | Small | Extends the control field | 50 | -0.2 | 200 | 5 |
| Transistor | Medium | Restores voltage around it | 200 | -0.25 | 200 | 5 |
| Resistor | Small | Turns current into heat, contains short circuits nearby | 250 | -1 | 250 | 5 |
| Capacitor | Medium | Absorbs the swings of its section | 350 | -3 | 250 | |
| Supercapacitor | Medium | Holds a few seconds of supply | 400 | +5 on release | 300 | |
| Thermistor | Small | Shows the heat around it | 100 | -0.25 | 150 | 5 |
| Coil | Medium | Shields its zone from interference | 500 | -6 | 500 | 15 |
| Microprocessor | Large | Produces units | 600 | -2 | 900 | |
| Chipset | Large | Researches the upgrades of units | 500 | -1.5 | 800 | |
| Fuse (new) | Small | Ends a section of the grid | 50 | 0 | 100 | |
| Spark gap (new) | Medium | Defense: arcs at the nearest enemy | 250 | -2 firing | 400 | 6 |
| Crystal (new) | Small | Raises the overclock of the producers around it | 150 | -0.5 | 150 | 5 |
| LED (new) | Small | Casts a lit zone | 75 | -0.2 | 100 | 6 |

| Unit | Role | Copper | Current (A), active | Life | Damage |
|---|---|---|---|---|---|
| Solderer | Builder | 100 | -0.4 | 50 | |
| Smelter | Extracts copper, melts dormant enemy units | 125 | -0.4 | 55 | |
| Macro Electron | Scout, needs no field, cannot fight | 75 | 0 | 40 | |
| Static | Short-range fighter | 150 | -0.6 | 70 | 2 to 5 |
| Arc Caster | Ranged fighter | 200 | -0.8 | 75 | 4 to 8 |

### Controls

- **P-40 Actions.** The rules read named actions (select, order, build, reset, overclock, zoom), bound for each device
  with the input actions of the engine. The hints on screen are those of the device last used.
- **P-41 Snapping cursor.** With a stick or a finger the cursor goes to what matters: footprints, components, squads,
  the edge of the field.
- **P-42 Squads.** Units of one kind that stand together are selected as one.
- **P-43 Build ring.** A ring around the footprint shows the components its size takes, with their cost, the same for
  the three devices.
- **P-44 Bindings.** Mouse and keys: left click selects, right click orders, wheel zooms, Space resets, Tab goes to the
  last alert. Gamepad: left stick points, right stick moves the view, triggers zoom, A selects and builds, X orders, Y
  resets. Touch: tap selects and orders, drag moves the view, pinch zooms, long press selects all of a kind.

### Picture and sound

- **P-53 Electricity is the interface.** Current runs along the traces as pulses in the color of the player: their
  speed is the load, their brightness the voltage. A trip kills the lights of its section.
- **P-56 Sound.** The hum of the grid rises with the load; the music gains a layer as the match heats up.

## Open questions

- **Q-03 Campaign.** Recommendation: skirmish first, then a short campaign of boards that teaches one rule each.
- **Q-05 Sight.** Recommendation: the board is always visible; enemy components and units are seen only inside the
  player's fields and lit zones.
- **Q-06 Pause.** Recommendation: a pause in solo play.

## Not now

- A Jammer unit that shrinks the enemy fields around it, and a Surge unit that spends itself to load an enemy section.

## Logo

The logo is the inrush curve, a copper track between two vias: nothing, the peak at switch-on, the steady current. Its
sources are in [docs/logo](logo): `logo.svg`, `icon.svg` and `icon-small.svg`, written by
[generate-logo.py](logo/generate-logo.py) from the title
(`python3 -I docs/logo/generate-logo.py <folder> "Voltage Damper"`, then the three files take their short names). The
desktop application takes its icons from them, `desktop/src/main/package/icon.png`, `icon.ico` and `icon.icns`. The
Android application, the window, the web page and the iOS application have no icon of the game yet.
