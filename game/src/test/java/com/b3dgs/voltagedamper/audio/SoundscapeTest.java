/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.voltagedamper.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.WavDecoder;
import com.b3dgs.lionengine.composition.GameLaunch;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.voltagedamper.Game;
import com.b3dgs.voltagedamper.board.BoardLoader;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.opponent.Opponent;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;
import com.b3dgs.voltagedamper.save.Settings;
import com.b3dgs.voltagedamper.view.BoardView;
import com.b3dgs.voltagedamper.view.Marks;
import com.b3dgs.voltagedamper.world.Colony;
import com.b3dgs.voltagedamper.world.World;

/**
 * Test {@link Soundscape}, {@link Speaker}, {@link Music} and {@link Ear} on a backend without any output.
 */
final class SoundscapeTest
{
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / Game.RATE;
    /** Precision of a gain. */
    private static final double PRECISION = 1.0E-9;

    /** The game resources. */
    private final Resources resources = Game.createResources();
    /** The launch, for its box of events. */
    private final GameLaunch launch = new GameLaunch(Game.createOptions(),
                                                     new HeadlessPlatform(48, 32),
                                                     new RecordingBackend(),
                                                     () -> 0L);
    /** The backend, with room for every sound of a test. */
    private final FakeAudioBackend backend = new FakeAudioBackend(launch.getInbox());
    /** The sounds of the engine. */
    private final Audio audio = new Audio(backend);
    /** The match. */
    private final World world = new World(BoardLoader.load(resources, "radio"));
    /** What the player has. */
    private final Colony player = world.getColony(Side.PLAYER);
    /** What the player points at. */
    private final Marks marks = new Marks();
    /** The view, on the whole board. */
    private final BoardView view = new BoardView(48, 32);
    /** The names of the files, by their samples. */
    private final Map<Integer, String> names = new HashMap<>();
    /** The count of the sounds already read. */
    private int read;

    /**
     * Create the test.
     * 
     * @throws IOException If a file cannot be read.
     */
    SoundscapeTest() throws IOException
    {
        super();
        for (final Cue cue : Cue.values())
        {
            name(cue.getFile());
        }
        for (final String part : getParts(false))
        {
            name(Speaker.PART + part);
        }
        for (final String part : getParts(true))
        {
            name(Speaker.ARC + part);
        }
        name(Speaker.HUM_FILE);
    }

    /**
     * Get the names of the components and of the units.
     * 
     * @param armed <code>true</code> for those that arc only.
     * @return The names.
     */
    private static List<String> getParts(boolean armed)
    {
        final List<String> parts = new ArrayList<>();
        for (final ComponentKind kind : ComponentKind.values())
        {
            if (!armed || kind.getWeapon() != null)
            {
                parts.add(kind.getPart());
            }
        }
        for (final UnitKind kind : UnitKind.values())
        {
            if (!armed || kind.getWeapon() != null)
            {
                parts.add(kind.getPart());
            }
        }
        return parts;
    }

    /**
     * Get what tells a sound from the others.
     * 
     * @param sound The sound.
     * @return A number made of its samples.
     */
    private static Integer identify(PcmBuffer sound)
    {
        final short[] samples = new short[sound.getFrames()];
        sound.readFrames(0, samples, 0, samples.length);
        return Integer.valueOf(Arrays.hashCode(samples));
    }

    /**
     * Learn a sound.
     * 
     * @param name The name of its file.
     * @throws IOException If it cannot be read.
     */
    private void name(String name) throws IOException
    {
        try (InputStream input = resources.open(Speaker.key(name)))
        {
            assertNull(names.put(identify(new WavDecoder().decode(input)), name), name);
        }
    }

    /**
     * Get the sounds started since the last call.
     * 
     * @return The names of their files, in order.
     */
    private List<String> hear()
    {
        final List<String> heard = new ArrayList<>();
        final List<PcmBuffer> played = backend.getPlayed();
        while (read < played.size())
        {
            final String name = names.get(identify(played.get(read)));
            if (name != null)
            {
                heard.add(name);
            }
            read++;
        }
        return heard;
    }

    /**
     * Let the sounds go on.
     * 
     * @param seconds The time, in seconds.
     */
    private void pass(double seconds)
    {
        backend.advance((int) Math.round(seconds * 22_050));
        launch.getInbox().deliverAll();
    }

    /**
     * Play the match and hear it.
     * 
     * @param sounds What is heard.
     * @param seconds The duration, in seconds.
     */
    private void play(Soundscape sounds, double seconds)
    {
        for (int i = 0; i < Math.round(seconds * Game.RATE); i++)
        {
            world.update(STEP);
            sounds.update(view, false, STEP);
            pass(STEP);
        }
    }

    /**
     * Test the music: its three layers start together, the calm one alone is heard, the drum comes under the title,
     * and everything stops once closed.
     */
    @Test
    void testMusic()
    {
        try (Soundscape sounds = new Soundscape(resources, audio))
        {
            sounds.apply(Settings.DEFAULTS.withMusic(Settings.VOLUMES));
            final List<Integer> voices = backend.getPlayingVoices();

            assertEquals(3, voices.size());
            for (final Integer voice : voices)
            {
                assertTrue(backend.isLooping(voice));
            }
            assertTrue(backend.getGain(voices.get(0)) > 0.0);
            assertEquals(0.0, backend.getGain(voices.get(1)), PRECISION);
            assertEquals(0.0, backend.getGain(voices.get(2)), PRECISION);

            play(sounds, 3.0);

            assertTrue(backend.getGain(voices.get(1)) > 0.0);
            assertEquals(0.0, backend.getGain(voices.get(2)), PRECISION);

            sounds.apply(Settings.DEFAULTS.withMusic(0));

            assertEquals(0.0, backend.getGain(voices.get(0)), PRECISION);
        }
        assertEquals(0, backend.getPlayingCount());
    }

    /**
     * Test that the layers of the music have whole numbers of bars of the same tempo, and repeat without a click.
     * 
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testLoops() throws IOException
    {
        final int bar = 2 * 22_050;
        for (final String name : List.of("ambient", "drive", "fight"))
        {
            try (InputStream input = resources.open(Music.key(name)))
            {
                final PcmBuffer layer = new WavDecoder().decode(input);
                final short[] ends = new short[2];
                layer.readFrames(0, ends, 0, 1);
                layer.readFrames(layer.getFrames() - 1, ends, 1, 1);

                assertEquals(0, layer.getFrames() % (8 * bar), name);
                assertTrue(Math.abs(ends[0] - ends[1]) < 400, name);
            }
        }
    }

    /**
     * Test that every component and every unit is heard when it is there, the new ones once.
     */
    @Test
    void testParts()
    {
        try (Soundscape sounds = new Soundscape(resources, audio))
        {
            for (final String part : getParts(false))
            {
                sounds.getSpeaker().playPart(part, view.getCenterX(), view.getCenterY());

                assertEquals(List.of(Speaker.PART + part), hear());

                pass(1.0);
            }
            for (final String part : getParts(true))
            {
                sounds.getSpeaker().playArc(part, view.getCenterX(), view.getCenterY());

                assertEquals(List.of(Speaker.ARC + part), hear());

                pass(1.0);
            }
            sounds.getSpeaker().playPart("unknown", 0.0, 0.0);
            sounds.getSpeaker().playArc("unknown", 0.0, 0.0);

            assertEquals(List.of(), hear());
        }
    }

    /**
     * Test what is heard of the orders of the player: the unit it selects, the order, what it opens, what is refused
     * and the component that is built, with the sound of the work.
     */
    @Test
    void testPlayer()
    {
        try (Soundscape sounds = new Soundscape(resources, audio))
        {
            sounds.follow(world, marks);
            sounds.update(view, false, STEP);

            assertEquals(List.of(Speaker.HUM_FILE), hear());

            marks.select(0);
            sounds.update(view, false, STEP);
            sounds.update(view, false, STEP);

            assertEquals(List.of("part-solderer"), hear());

            marks.obey();
            sounds.update(view, false, STEP);

            assertEquals(List.of("order"), hear());

            marks.lack();
            sounds.update(view, false, STEP);
            marks.update(STEP);
            sounds.update(view, false, STEP);

            assertEquals(List.of("refuse"), hear());

            final int free = player.getGrid().find(20.5, 20.0, 0.0);
            assertTrue(marks.getRing().open(world, free));
            sounds.update(view, false, STEP);

            assertEquals(List.of("focus"), hear());

            marks.getRing().close();
            assertTrue(player.build(0, free, ComponentKind.RELAY));
            play(sounds, 15.0);
            final List<String> heard = hear();

            assertTrue(heard.contains("solder"), heard::toString);
            assertEquals(1, heard.stream().filter("part-diode"::equals).count());
        }
    }

    /**
     * Test what is heard of a whole match of two computers: its work, its units, its arcs, its losses and its end,
     * with the music of the fight, and that the match is the same as without sound.
     */
    @Test
    void testMatch()
    {
        final World silent = new World(BoardLoader.load(resources, "radio"));
        final List<Opponent> players = List.of(new Opponent(world, Side.PLAYER),
                                               new Opponent(world, Side.OPPONENT),
                                               new Opponent(silent, Side.PLAYER),
                                               new Opponent(silent, Side.OPPONENT));
        final List<String> heard = new ArrayList<>();
        double fight = 0.0;
        long steps = 0L;
        try (Soundscape sounds = new Soundscape(resources, audio))
        {
            sounds.follow(world, marks);
            while (world.getWinner() == null && steps < 1800L * Game.RATE)
            {
                for (final Opponent one : players)
                {
                    one.update(STEP);
                }
                world.update(STEP);
                silent.update(STEP);
                sounds.update(view, false, STEP);
                pass(STEP);
                fight = Math.max(fight, sounds.getMusic().getFighting());
                steps++;
            }
            heard.addAll(hear());
            sounds.update(view, false, STEP);
            final List<String> after = hear();

            assertFalse(after.contains("victory") || after.contains("defeat"), after::toString);
        }

        for (final String name : List.of("extract",
                                         "solder",
                                         "part-static",
                                         "part-microprocessor",
                                         "arc-static",
                                         "lost-unit",
                                         "lost-part"))
        {
            assertTrue(heard.contains(name), name);
        }
        assertTrue(heard.contains(world.getWinner() == Side.PLAYER ? "victory" : "defeat"));
        assertEquals(1.0, fight, 0.3);
        assertEquals(world.getWinner(), silent.getWinner());
        assertEquals(world.getUnitCount(), silent.getUnitCount());
    }

    /**
     * Test that a place is heard on its side, less when it is far, and that the pause muffles the music.
     */
    @Test
    void testPlaceAndPause()
    {
        try (Soundscape sounds = new Soundscape(resources, audio))
        {
            sounds.apply(Settings.DEFAULTS);
            final int music = backend.getPlayingVoices().get(0);
            final double open = backend.getLowPass(music);
            final Speaker speaker = sounds.getSpeaker();
            speaker.listen(24.0, 16.0, 10.0);
            speaker.play(Cue.SOLDER, 20.0, 16.0);
            speaker.play(Cue.SOLDER, 36.0, 16.0);
            final List<Integer> voices = backend.getPlayingVoices();
            final int near = voices.get(voices.size() - 2);
            final int far = voices.get(voices.size() - 1);

            assertTrue(backend.getPan(near) < 0.0);
            assertTrue(backend.getPan(far) > 0.0);
            assertTrue(backend.getGain(near) > backend.getGain(far));
            assertEquals(1.0, backend.getPitch(near), 0.07);
            assertNotEquals(backend.getPitch(near), backend.getPitch(far));

            sounds.follow(world, marks);
            sounds.update(view, true, STEP);

            assertNotEquals(open, backend.getLowPass(music));

            sounds.update(view, false, STEP);

            assertEquals(open, backend.getLowPass(music));
            assertFalse(backend.isOutputPaused());
        }
    }

    /**
     * Test the gains of the volumes.
     */
    @Test
    void testVolumes()
    {
        assertEquals(0.0, Speaker.toGain(-1), PRECISION);
        assertEquals(0.0, Speaker.toGain(0), PRECISION);
        assertEquals(0.25, Speaker.toGain(5), PRECISION);
        assertEquals(1.0, Speaker.toGain(Settings.VOLUMES), PRECISION);
        assertEquals(1.0, Speaker.toGain(99), PRECISION);
    }
}
