#!/usr/bin/env python3
"""Generates the music and the sounds of Voltage Damper.

Usage (from the repository root, Python 3 alone):
    python3 -I game/src/assets/generate-sounds.py                    write the game resources
    python3 -I game/src/assets/generate-sounds.py --check            check that the committed files are these bytes
    python3 -I game/src/assets/generate-sounds.py --output <folder>  write the outputs elsewhere

Everything is computed here from oscillators, filters and fixed seeds: no recording, no sample, no generative model, so
the sounds share the license of the repository. Only sums, products and quotients are used, the sine too, so that
every system writes the same bytes.

Every file is a WAV of 16 bits, one channel, RATE samples per second:
    sounds/part-<name>.wav  what a component or a unit sounds like, when it is ready and when it is selected
    sounds/arc-<name>.wav   the arc of each one that fights
    sounds/<name>.wav       the other sounds of a match and of the menus; hum.wav repeats without a seam
    music/ambient.wav       the calm layer of the music: pads, the buzz of the mains, sparks
    music/drive.wav         the layer of an active grid: bass and drum, half as long
    music/fight.wav         the layer of a fight: lead, chords and snare, half as long
The layers have the same tempo and the same chords and are played together.
"""
from array import array
from pathlib import Path
import argparse
import io
import json
import random
import sys
import wave

ROOT = Path(__file__).resolve().parents[3]
RESOURCES = ROOT / "game/src/main/resources/com/b3dgs/voltagedamper"
RATE = 22050
PEAK = 30000
# How loud the loudest tenth of a second of each file is, and the level its peaks are rounded from.
LOUD = 0.24
ROUND = 0.55
TABLE = 2048
PI = 3.141592653589793
# The mains of the board: what buzzes is tuned on it, an E.
MAINS = 82.41
BEAT = RATE // 2
BAR = 4 * BEAT
LOOP = 8 * BAR
# The chords of the music, two bars each: the root in semitones from E, then the chord.
CHORDS = ((0, (0, 3, 7)), (-4, (0, 4, 7)), (5, (0, 3, 7)), (-5, (0, 4, 7)))


def fail(message):
    """Stop with an error."""
    sys.exit(f"generate-sounds: {message}")


# ---------------------------------------------------------------------------------------------------------------------
# Signals: lists of samples around 0


def sine(turn):
    """Return the sine of an angle in turns, by its series."""
    turn = turn - int(turn)
    sign = 1.0
    if turn >= 0.5:
        turn, sign = turn - 0.5, -1.0
    if turn > 0.25:
        turn = 0.5 - turn
    angle = 2.0 * PI * turn
    square = angle * angle
    term, total = angle, angle
    for rank in range(1, 9):
        term = -term * square / ((2 * rank) * (2 * rank + 1))
        total += term
    return sign * total


SINES = [sine(rank / TABLE) for rank in range(TABLE)]
SHAPES = {}


def shape(name, count):
    """Return one turn of a wave made of its first harmonics, so that none is over the half of the rate."""
    key = (name, count)
    if key not in SHAPES:
        wave_form = [0.0] * TABLE
        for harmonic in range(1, count + 1):
            if name == "square" and harmonic % 2 == 0:
                continue
            level = 1.0 / harmonic
            for rank in range(TABLE):
                wave_form[rank] += level * SINES[rank * harmonic % TABLE]
        top = max(wave_form)
        SHAPES[key] = [value / top for value in wave_form]
    return SHAPES[key]


def tone(name, pitch, count, end=None, level=1.0, phase=0.0):
    """Return a wave of a frequency, which slides to another one when it is given."""
    last = pitch if end is None else end
    harmonics = 1 if name == "sine" else max(1, min(40, int(RATE * 0.45 / max(pitch, last))))
    table = shape("sine" if name == "sine" else name, harmonics)
    step = pitch * TABLE / RATE
    slide = (last - pitch) * TABLE / RATE / max(1, count)
    place = phase * TABLE
    made = []
    for _ in range(count):
        made.append(level * table[int(place) % TABLE])
        place += step
        step += slide
    return made


def wobble(pitch, count, rate, depth, level=1.0, fall=0.0):
    """Return a sine whose frequency moves around its own, and falls with the time."""
    made = []
    place, turn = 0.0, 0.0
    for rank in range(count):
        made.append(level * SINES[int(place) % TABLE])
        now = pitch * (1.0 + depth * SINES[int(turn) % TABLE]) * (1.0 - fall * rank / count)
        place += now * TABLE / RATE
        turn += rate * TABLE / RATE
    return made


def noise(seed, count, level=1.0):
    """Return a white noise."""
    chance = random.Random(seed)
    return [level * (2.0 * chance.random() - 1.0) for _ in range(count)]


def sparks(seed, count, first, last, pitch=3200.0, decay=0.965):
    """Return the crackle of an arc: clicks at random, first then last per second, each one rings for an instant."""
    chance = random.Random(seed)
    made = [0.0] * count
    low, band = 0.0, 0.0
    cut = 2.0 * sine(min(0.15, pitch / RATE / 2.0))
    damp = 1.0 - decay + 0.12
    for rank in range(count):
        rate = first + (last - first) * rank / count
        push = 0.0
        if chance.random() < rate / RATE:
            push = (1.0 if chance.random() < 0.5 else -1.0) * (0.35 + 0.65 * chance.random())
        high = push * 3.0 - low - damp * band
        band += cut * high
        low += cut * band
        made[rank] = band + push * 0.5
    return made


def bend(cut):
    """Return the factor of a filter for a frequency, which runs twice for each sample."""
    return 2.0 * sine(min(0.083, cut / RATE / 4.0))


def filtered(signal, cut, resonance=0.0, kind="low", end=None):
    """Return a signal through a filter: what is under, over or around a frequency, which can slide to another one."""
    last = cut if end is None else end
    low, band, high = 0.0, 0.0, 0.0
    damp = 1.4 - 1.3 * resonance
    size = len(signal)
    made = []
    factor = bend(cut)
    for rank, value in enumerate(signal):
        if last != cut and rank % 64 == 0:
            factor = bend(cut + (last - cut) * rank / size)
        for _ in range(2):
            high = value - low - damp * band
            band += factor * high
            low += factor * band
        made.append(low if kind == "low" else band if kind == "band" else high)
    return made


def driven(signal, gain):
    """Return a signal pushed into saturation."""
    return [gain * value / (1.0 + abs(gain * value)) for value in signal]


def faded(signal, attack, release, hold=1.0):
    """Return a signal with a start and an end in seconds, and a fall in between: what is left at its end."""
    size = len(signal)
    start = max(1, int(attack * RATE))
    stop = max(1, int(release * RATE))
    return [value * min(1.0, rank / start) * min(1.0, (size - 1 - rank) / stop)
            * (1.0 + (hold - 1.0) * rank / size) for rank, value in enumerate(signal)]


def struck(signal, seconds):
    """Return a signal that dies as what is struck does, 60 dB in a time."""
    factor = 1.0
    step = 1.0 - 6.9 / (seconds * RATE)
    made = []
    for value in signal:
        made.append(value * factor)
        factor *= step
    return [value * min(1.0, (rank + 1) / 40) for rank, value in enumerate(made)]


def mix(*signals):
    """Return the sum of signals of any lengths."""
    made = [0.0] * max(len(signal) for signal in signals)
    for signal in signals:
        for rank, value in enumerate(signal):
            made[rank] += value
    return made


def after(seconds, signal):
    """Return a signal that starts later."""
    return [0.0] * int(seconds * RATE) + signal


def put(track, place, signal, level=1.0):
    """Add a signal to a track that repeats: what is after its end is at its start."""
    size = len(track)
    for rank, value in enumerate(signal):
        track[(place + rank) % size] += level * value


def samples(seconds):
    """Return the samples of a time."""
    return int(seconds * RATE)


def note(semitones, base=MAINS):
    """Return the frequency of a note, in semitones from a base."""
    octave, rest = divmod(semitones, 12)
    ratios = (1.0, 1.0594630943592953, 1.122462048309373, 1.189207115002721, 1.2599210498948732, 1.3348398541700344,
              1.4142135623730951, 1.4983070768766815, 1.5874010519681994, 1.681792830507429, 1.7817974362806785,
              1.8877486253633868)
    return base * ratios[rest] * (2.0 ** octave)


def buzz(seconds, pitch=MAINS, seed=1, level=1.0):
    """Return the buzz of a live part: a rough wave that stutters."""
    count = samples(seconds)
    chance = random.Random(seed)
    rough = filtered(driven(tone("saw", pitch, count), 3.0), 1400.0, 0.5, "band")
    gate, now = [], 1.0
    goal = 1.0
    for rank in range(count):
        if rank % 220 == 0:
            goal = 0.35 + 0.65 * chance.random()
        now += (goal - now) * 0.01
        gate.append(now)
    return [level * value * gate[rank] for rank, value in enumerate(rough)]


def blips(pitches, length, name="square", level=0.5):
    """Return short notes, one after the other."""
    made = []
    for pitch in pitches:
        made += faded(tone(name, pitch, samples(length), level=level), 0.002, length * 0.5)
    return made


# ---------------------------------------------------------------------------------------------------------------------
# The components and the units


def parts():
    """Return what each component and each unit sounds like, by its name."""
    chance = random.Random(8086)
    data = [note(chance.choice((12, 15, 19, 22, 24, 27, 31)), 2 * MAINS) for _ in range(9)]
    return {
        "transformer": mix(struck(tone("sine", 62.0, samples(0.5), 48.0), 0.4),
                           faded(mix(tone("saw", MAINS, samples(1.1), level=0.35), tone("sine", 2 * MAINS, samples(1.1)),
                                     buzz(1.1, 2 * MAINS, 3, 0.5)), 0.25, 0.6)),
        "diode": blips((note(24), note(31)), 0.09, "sine", 0.8) + struck(tone("sine", note(36), samples(0.3)), 0.3),
        "fuse": mix(struck(tone("sine", 2380.0, samples(0.4)), 0.35), struck(tone("sine", 3611.0, samples(0.4)), 0.2),
                    struck(noise(5, samples(0.05)), 0.03)),
        "microprocessor": blips(data, 0.055, "square", 0.5) + struck(tone("square", note(24), samples(0.2)), 0.2),
        "spark-gap": mix(faded(sparks(7, samples(0.7), 900, 60), 0.005, 0.2),
                         faded(buzz(0.5, MAINS * 1.5, 9, 0.5), 0.02, 0.3)),
        "resistor": mix(faded(filtered(noise(11, samples(0.7), 0.7), 2400.0, 0.3, "band", 700.0), 0.05, 0.5),
                        faded(tone("saw", MAINS, samples(0.6), level=0.2), 0.05, 0.4)),
        "thermistor": faded(tone("sine", 420.0, samples(0.45), 1150.0, 0.8), 0.02, 0.15)
                      + struck(tone("sine", 1150.0, samples(0.2)), 0.15),
        "led": mix(struck(tone("sine", note(43), samples(0.35)), 0.3),
                   after(0.04, struck(tone("sine", note(48), samples(0.3), level=0.6), 0.25))),
        "crystal": mix(struck(tone("sine", 2637.0, samples(1.1)), 1.0), struck(tone("sine", 3951.0, samples(1.0)), 0.7),
                       struck(tone("sine", 2644.0, samples(1.1), level=0.7), 1.0)),
        "thermopile": faded(filtered(mix(*(tone("saw", note(step) * 1.003, samples(0.9), level=0.35)
                                           for step in (12, 15, 19, 24))), 300.0, 0.3, "low", 2200.0), 0.3, 0.35),
        "transistor": mix(struck(noise(13, samples(0.03)), 0.02),
                          after(0.03, faded(tone("square", note(12), samples(0.12), level=0.6), 0.002, 0.03)),
                          after(0.18, faded(tone("square", note(24), samples(0.2), level=0.6), 0.002, 0.12))),
        "capacitor": faded(filtered(tone("saw", 110.0, samples(0.4), 660.0), 900.0, 0.5, "low", 3600.0), 0.05, 0.01)
                     + mix(struck(tone("sine", 190.0, samples(0.2), 80.0), 0.15), struck(noise(17, samples(0.05)), 0.04)),
        "supercapacitor": faded(filtered(tone("saw", 55.0, samples(0.8), 440.0), 500.0, 0.6, "low", 3400.0), 0.1, 0.01)
                          + mix(struck(tone("sine", 140.0, samples(0.35), 50.0, 1.2), 0.3),
                                struck(sparks(19, samples(0.3), 900, 100), 0.25)),
        "coil": struck(wobble(note(19), samples(0.9), 17.0, 0.12, fall=0.35), 0.8),
        "chipset": mix(*(after(0.07 * rank, struck(tone("square", note(step), samples(0.5), level=0.45), 0.45))
                         for rank, step in enumerate((12, 19, 24, 27, 31, 36)))),
        "solderer": blips((note(31), note(28), note(34)), 0.05, "square", 0.4)
                    + faded(filtered(noise(23, samples(0.25), 0.8), 4200.0, 0.3, "band"), 0.02, 0.15),
        "smelter": mix(faded(filtered(tone("saw", 70.0, samples(0.5), 125.0), 400.0, 0.7, "low", 1500.0), 0.03, 0.2),
                       faded(driven(tone("square", 35.0, samples(0.5), 62.0, 0.5), 2.0), 0.03, 0.2)),
        "static": mix(faded(buzz(0.35, 2 * MAINS, 29, 1.0), 0.005, 0.12),
                      faded(sparks(31, samples(0.35), 300, 700), 0.01, 0.1)),
        "arc-caster": mix(faded(wobble(300.0, samples(0.55), 31.0, 0.08, 0.7, -1.6), 0.04, 0.1),
                          after(0.4, struck(sparks(37, samples(0.3), 1500, 100), 0.25))),
    }


def arcs():
    """Return the arc of each one that fights, by its name."""
    return {
        "static": mix(struck(sparks(41, samples(0.18), 2600, 300, 3800.0), 0.16),
                      struck(tone("saw", 1500.0, samples(0.12), 260.0, 0.4), 0.1)),
        "arc-caster": mix(struck(sparks(43, samples(0.4), 2400, 150, 2600.0), 0.38),
                          struck(filtered(noise(47, samples(0.3)), 5200.0, 0.4, "band", 500.0), 0.25),
                          struck(tone("saw", 900.0, samples(0.25), 110.0, 0.5), 0.2)),
        "spark-gap": mix(struck(noise(53, samples(0.06), 1.2), 0.05),
                         struck(sparks(59, samples(0.5), 3200, 120, 1900.0), 0.45),
                         struck(tone("sine", 170.0, samples(0.3), 55.0), 0.25),
                         struck(buzz(0.35, MAINS, 61, 0.8), 0.3)),
    }


def events():
    """Return the other sounds of a match and of the menus, by their name."""
    down = filtered(tone("saw", 420.0, samples(1.3), 28.0), 3000.0, 0.5, "low", 120.0)
    up = filtered(tone("saw", 40.0, samples(0.8), 330.0), 200.0, 0.5, "low", 3200.0)
    return {
        "solder": faded(mix(filtered(noise(67, samples(0.5), 0.7), 5200.0, 0.2, "band"),
                            sparks(71, samples(0.5), 220, 220, 4200.0)), 0.06, 0.2),
        "extract": mix(struck(tone("square", 196.0, samples(0.14), 147.0, 0.5), 0.1),
                       struck(filtered(noise(73, samples(0.25)), 900.0, 0.7, "band", 400.0), 0.2),
                       after(0.12, struck(tone("sine", 1870.0, samples(0.2), level=0.35), 0.15))),
        "salvage": mix(faded(filtered(noise(79, samples(0.5), 0.9), 700.0, 0.5, "band", 2600.0), 0.05, 0.2),
                       faded(tone("saw", 90.0, samples(0.5), 60.0, 0.5), 0.05, 0.2)),
        "lost-unit": mix(struck(noise(83, samples(0.25)), 0.2), struck(sparks(89, samples(0.5), 1600, 80), 0.45),
                         struck(tone("sine", 320.0, samples(0.3), 60.0), 0.28)),
        "lost-part": mix(struck(filtered(noise(97, samples(1.2), 1.6), 2600.0, 0.1, "low", 200.0), 1.0),
                         struck(tone("sine", 120.0, samples(0.9), 32.0, 1.3), 0.8),
                         struck(sparks(101, samples(1.1), 1500, 60), 1.0)),
        "trip": mix(struck(tone("sine", 95.0, samples(0.3), 40.0, 1.2), 0.22), struck(noise(103, samples(0.04)), 0.03),
                    faded(sparks(107, samples(0.6), 1800, 50), 0.001, 0.2), after(0.05, faded(down, 0.005, 0.5))),
        "reset": mix(struck(noise(109, samples(0.03)), 0.02), faded(up, 0.02, 0.02))
                 + struck(mix(tone("sine", note(24), samples(0.5), level=0.7), tone("sine", note(31), samples(0.5))), 0.45),
        "alert": (blips((note(26),), 0.11, "square", 0.6) + [0.0] * samples(0.05)) * 2,
        "order": blips((note(26), note(33)), 0.045, "square", 0.45),
        "refuse": faded(mix(tone("square", 110.0, samples(0.22), 98.0, 0.5), tone("square", 117.0, samples(0.22), 104.0, 0.5)),
                        0.003, 0.05),
        "victory": mix(*(after(0.16 * rank, struck(mix(tone("saw", note(step), samples(1.3), level=0.35),
                                                       tone("square", note(step) * 1.004, samples(1.3), level=0.3)), 1.2))
                         for rank, step in enumerate((12, 16, 19, 24, 28, 31)))),
        "defeat": mix(*(after(0.3 * rank, struck(mix(tone("saw", note(step), samples(1.4), level=0.4),
                                                     buzz(1.2, note(step - 12), 113 + rank, 0.4)), 1.3))
                        for rank, step in enumerate((15, 12, 8, 3)))),
        "focus": struck(tone("square", note(31), samples(0.05), level=0.5), 0.045),
        "choose": mix(struck(sparks(127, samples(0.1), 2500, 200, 3000.0), 0.08),
                      blips((note(24), note(36)), 0.05, "square", 0.5)),
        "back": blips((note(31), note(19)), 0.05, "square", 0.45),
        "hum": hum(),
    }


def hum():
    """Return the hum of the grid, two seconds that repeat: waves of whole turns only."""
    count = 2 * RATE
    made = [0.0] * count
    for pitch, level in ((50, 0.6), (100, 1.0), (150, 0.35), (200, 0.5), (300, 0.3), (500, 0.18), (700, 0.14),
                         (1100, 0.08), (1300, 0.06)):
        for rank in range(count):
            sway = 1.0 + 0.25 * SINES[(rank * (1 + pitch % 3) * TABLE // count) % TABLE]
            made[rank] += level * sway * SINES[(rank * pitch * 2 * TABLE // count) % TABLE]
    return made


# ---------------------------------------------------------------------------------------------------------------------
# The music


def chord_at(bar):
    """Return the root and the chord of a bar."""
    return CHORDS[bar // 2 % len(CHORDS)]


def kick():
    """Return the drum."""
    return mix(struck(tone("sine", 150.0, samples(0.05), 62.0), 0.3),
               after(0.05, struck(tone("sine", 62.0, samples(0.2), 42.0), 0.2)), struck(noise(131, samples(0.01), 0.4), 0.008))


def ambient():
    """Return the calm layer: two times the chords, with the pads, the buzz, the sparks and a slow melody."""
    track = [0.0] * (2 * LOOP)
    for turn in range(8):
        root, steps = CHORDS[turn % len(CHORDS)]
        count = 2 * BAR + BEAT
        voices = []
        for rank, step in enumerate(steps + (12,)):
            pitch = note(root + step, 2 * MAINS)
            voices.append(tone("saw", pitch * 0.997, count, level=0.25, phase=0.13 * rank))
            voices.append(tone("saw", pitch * 1.004, count, level=0.25, phase=0.29 * rank))
        opened = 500.0 + 260.0 * (turn % 4)
        pad = filtered(mix(*voices), opened, 0.25, "low", opened * 2.1)
        put(track, turn * 2 * BAR, faded(pad, 0.9, 1.0), 0.55)
        put(track, turn * 2 * BAR, faded(tone("sine", note(root, MAINS / 2 if root > 2 else MAINS), count), 0.3, 0.8), 0.4)
        put(track, turn * 2 * BAR + BAR, faded(buzz(1.9, note(root), 200 + turn), 0.7, 0.6), 0.45)
    chance = random.Random(1989)
    for _ in range(26):
        place = chance.randrange(2 * LOOP)
        length = 0.08 + 0.5 * chance.random()
        crackle = faded(sparks(chance.randrange(9999), samples(length), 900, 90, 1800.0 + 2400.0 * chance.random()),
                        0.002, length * 0.5)
        put(track, place, crackle, 0.12 + 0.2 * chance.random())
    melody = (24, None, 19, None, 27, None, None, 26, None, None, 22, None, 19, None, None, None)
    for bar in range(0, 16, 2):
        root, _ = chord_at(bar)
        for rank, step in enumerate(melody):
            if step is None:
                continue
            pluck = struck(filtered(tone("square", note(step + (0 if root in (0, -4) else root % 12 - 7)), samples(0.9),
                                         level=0.5), 1900.0, 0.4, "low", 500.0), 0.8)
            for echo, level in ((0, 0.34), (3 * BEAT // 4, 0.17), (6 * BEAT // 4, 0.08)):
                put(track, bar * BAR + rank * BEAT // 2 + echo, pluck, level)
    return track


def drive():
    """Return the layer of an active grid: the bass, the drum and the closed hats."""
    track = [0.0] * LOOP
    drum = kick()
    hat = struck(filtered(noise(137, samples(0.06)), 7000.0, 0.0, "high"), 0.05)
    for beat in range(LOOP // BEAT):
        put(track, beat * BEAT, drum, 0.8)
        put(track, beat * BEAT + BEAT // 2, hat, 0.22)
    figure = (0, 0, 12, 0, 0, 7, 0, 10)
    for bar in range(8):
        root, _ = chord_at(bar)
        for rank, step in enumerate(figure * 2):
            opened = 500.0 + 220.0 * (rank % 5) + 120.0 * bar
            pitch = note(root + step, MAINS / 2 if root > 2 else MAINS)
            pluck = filtered(tone("saw", pitch, BEAT // 4 + 300), opened * 2.0, 0.72, "low", opened * 0.5)
            put(track, bar * BAR + rank * BEAT // 4, faded(driven(pluck, 1.6), 0.003, 0.03, 0.5), 0.55)
        if bar % 2:
            put(track, bar * BAR + 3 * BEAT, faded(buzz(0.45, note(root + 12), 300 + bar), 0.01, 0.2), 0.5)
    return track


def fight():
    """Return the layer of a fight: the lead, the chords in saturation, the snare, the open hats and the sparks."""
    track = [0.0] * LOOP
    snare = mix(struck(filtered(noise(139, samples(0.2)), 1800.0, 0.2, "band"), 0.18),
                struck(tone("sine", 210.0, samples(0.12), 150.0, 0.6), 0.1),
                struck(sparks(149, samples(0.15), 2500, 400), 0.14))
    hat = struck(filtered(noise(151, samples(0.04)), 6500.0, 0.0, "high"), 0.03)
    for beat in range(LOOP // BEAT):
        if beat % 2:
            put(track, beat * BEAT, snare, 0.75)
        for rank in range(4):
            put(track, beat * BEAT + rank * BEAT // 4, hat, 0.2 if rank % 2 else 0.11)
    for bar in range(8):
        root, steps = chord_at(bar)
        ladder = [root + step + 12 * octave for octave in range(2) for step in steps]
        for rank in range(16):
            step = ladder[(rank * 5 + bar) % len(ladder)]
            opened = 1100.0 + 130.0 * rank
            lead = filtered(tone("saw", note(step, 4 * MAINS), BEAT // 4 + 400, level=0.7), opened, 0.75, "low", 800.0)
            put(track, bar * BAR + rank * BEAT // 4, faded(lead, 0.003, 0.03, 0.4), 0.3)
            put(track, bar * BAR + rank * BEAT // 4 + 3 * BEAT // 4, faded(lead, 0.003, 0.03, 0.4), 0.12)
        for place, length in ((0, 0.42), (3 * BEAT // 2, 0.2), (5 * BEAT // 2, 0.55)):
            count = samples(length)
            power = driven(mix(*(tone("saw", note(root + step, MAINS * (1 if root > 2 else 2)) * tuned, count, level=0.5)
                                 for step, tuned in ((0, 1.0), (7, 1.002), (12, 0.998)))), 5.0)
            put(track, bar * BAR + place, faded(filtered(power, 2300.0, 0.2), 0.004, 0.06), 0.28)
        if bar % 4 == 3:
            put(track, bar * BAR + 2 * BEAT, faded(sparks(160 + bar, BAR // 2, 60, 1900, 2600.0), 0.3, 0.02), 0.35)
    return track


# ---------------------------------------------------------------------------------------------------------------------
# Files


def wav(signal):
    """Return the bytes of a WAV: as loud as every other where it is the loudest, its peaks rounded under the limit."""
    size = len(signal)
    window = min(size, samples(0.1))
    loudest = max(sum(value * value for value in signal[start:start + window])
                  for start in range(0, size - window + 1, max(1, window // 2))) / window
    low, high = 0.0, max(1.0, loudest)
    for _ in range(60):
        middle = (low + high) / 2.0
        low, high = (middle, high) if middle * middle < loudest else (low, middle)
    gain = LOUD / max(high, 1.0e-9)
    values = array("h")
    for value in signal:
        level = abs(value) * gain
        over = level - ROUND
        level = level if over <= 0.0 else ROUND + over / (1.0 + over / (1.0 - ROUND))
        values.append(int(PEAK * (level if value > 0.0 else -level)))
    if sys.byteorder == "big":
        values.byteswap()
    output = io.BytesIO()
    with wave.open(output, "wb") as written:
        written.setnchannels(1)
        written.setsampwidth(2)
        written.setframerate(RATE)
        written.writeframes(values.tobytes())
    return output.getvalue()


def provenance(names):
    """Return a provenance file for generated sounds."""
    entry = {"author": "Byron 3D Games Studio", "source": "generated", "license": "GPL-3.0-or-later",
             "tools": ["Claude", "Python"], "comment": "Written by game/src/assets/generate-sounds.py"}
    return (json.dumps({"format": "game.provenance", "version": 1, "files": {name: entry for name in sorted(names)}},
                       indent=2) + "\n").encode("utf-8")


def generate():
    """Return every generated file by its path in the resources."""
    made = {f"part-{name}": signal for name, signal in parts().items()}
    made.update({f"arc-{name}": signal for name, signal in arcs().items()})
    made.update(events())
    files = {f"sounds/{name}.wav": wav(signal) for name, signal in made.items()}
    files["sounds/provenance.json"] = provenance([f"{name}.wav" for name in made])
    music = {"ambient": ambient(), "drive": drive(), "fight": fight()}
    files.update({f"music/{name}.wav": wav(signal) for name, signal in music.items()})
    files["music/provenance.json"] = provenance([f"{name}.wav" for name in music])
    return files


def main(argv):
    """Write or check the files."""
    parser = argparse.ArgumentParser(description="Generate the music and the sounds.")
    parser.add_argument("--check", action="store_true", help="check the committed files instead of writing them")
    parser.add_argument("--output", help="folder written instead of the game resources")
    args = parser.parse_args(argv)
    files = generate()
    if args.check:
        problems = [name for name, data in files.items()
                    if not (RESOURCES / name).is_file() or (RESOURCES / name).read_bytes() != data]
        if problems:
            fail("not as committed: " + ", ".join(problems))
        print(f"OK: {len(files)} file(s) as committed")
        return
    target = Path(args.output) if args.output else RESOURCES
    for name, data in files.items():
        path = target / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
    print(f"Wrote {len(files)} file(s) to {target}")


if __name__ == "__main__":
    main(sys.argv[1:])
