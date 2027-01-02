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

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.audio.ShortSound;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.audio.SoundEmitter;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;
import com.b3dgs.voltagedamper.save.Settings;

/**
 * The sounds of the game, loaded until {@link #close()}. A sound with a place on the board is heard where it is, seen
 * from the center of the view: on its side, and less as it is far. The pitch changes a little each time, so that a
 * sound can be repeated without tiring.
 */
public final class Speaker implements AutoCloseable
{
    /** Folder of the sounds. */
    public static final String FOLDER = "sounds";
    /** Start of the file of what a component or a unit sounds like. */
    public static final String PART = "part-";
    /** Start of the file of the arc of what fights. */
    public static final String ARC = "arc-";
    /** The file of the buzz of a loaded grid, without end. */
    public static final String HUM_FILE = "hum";
    /** The sounds with a place that can play at once: more than the voices, so that each keeps its own place. */
    private static final int EMITTER_COUNT = 32;
    /** The most a pitch changes, as a share of it. */
    private static final double PITCH = 0.06;
    /** Priority of an arc. */
    private static final int ARC_PRIORITY = 40;
    /** Gain of an arc. */
    private static final double ARC_GAIN = 0.5;
    /** Priority of what a component or a unit sounds like. */
    private static final int PART_PRIORITY = 65;
    /** Gain of what a component or a unit sounds like. */
    private static final double PART_GAIN = 0.75;
    /** Seed of the pitches, which change nothing in a match. */
    private static final long SEED = 50L;

    /** The sounds of the engine. */
    private final Audio audio;
    /** What loads the sounds. */
    private final ShortSoundCache cache;
    /** The sounds, by the name of their file. */
    private final Map<String, ShortSound> sounds = new HashMap<>();
    /** What a component or a unit sounds like, by the name of its picture. */
    private final Map<String, ShortSound> parts = new HashMap<>();
    /** The arcs, by the name of the picture of what fights. */
    private final Map<String, ShortSound> arcs = new HashMap<>();
    /** The places of the last sounds. */
    private final SoundEmitter[] emitters = new SoundEmitter[EMITTER_COUNT];
    /** The chances of the pitches. */
    private final Random random = new Random(SEED);
    /** The buzz. */
    private final ShortSound hum;
    /** The voice of the buzz, {@link AudioBackend#NO_VOICE} until it is heard. */
    private int buzzing = AudioBackend.NO_VOICE;
    /** The rank of the next place. */
    private int next;

    /**
     * Get the file of a sound.
     * 
     * @param name Its name.
     * @return The file.
     */
    public static ResourceKey key(String name)
    {
        return new ResourceKey(FOLDER + "/" + name + ".wav");
    }

    /**
     * Load the sounds.
     * 
     * @param resources The game resources.
     * @param audio The sounds of the engine.
     * @throws com.b3dgs.lionengine.audio.AudioDecodingException If a file is not a sound.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file cannot be read.
     */
    public Speaker(Resources resources, Audio audio)
    {
        super();
        this.audio = audio;
        cache = new ShortSoundCache(resources);
        for (int i = 0; i < EMITTER_COUNT; i++)
        {
            emitters[i] = new SoundEmitter();
        }
        for (final Cue cue : Cue.values())
        {
            final ShortSound sound = load(cue.getFile(), cue.getGain());
            if (cue.isPlain())
            {
                sound.setGroup(MixerGroup.UI);
            }
        }
        for (final ComponentKind kind : ComponentKind.values())
        {
            loadPart(kind.getPart(), kind.getWeapon() != null);
        }
        for (final UnitKind kind : UnitKind.values())
        {
            loadPart(kind.getPart(), kind.getWeapon() != null);
        }
        hum = load(HUM_FILE, 0.0);
        hum.setLooping(true);
    }

    /**
     * Set the volume of the effects and of the menus.
     * 
     * @param volume The volume, from 0 to {@link Settings#VOLUMES}.
     */
    public void setVolume(int volume)
    {
        final double gain = toGain(volume);
        audio.getGroup(MixerGroup.EFFECTS).setGain(gain);
        audio.getGroup(MixerGroup.UI).setGain(gain);
    }

    /**
     * Get the gain of a volume: its square, as an ear hears it.
     * 
     * @param volume The volume, from 0 to {@link Settings#VOLUMES}.
     * @return The gain, from 0 to 1.
     */
    static double toGain(int volume)
    {
        final double share = Math.max(0, Math.min(Settings.VOLUMES, volume)) / (double) Settings.VOLUMES;
        return share * share;
    }

    /**
     * Set where the player looks from.
     * 
     * @param x The center of the view, horizontally, in cells.
     * @param y The center of the view, vertically, in cells.
     * @param width The width of the view, in cells: a sound within half of it is heard as if it were at the center.
     */
    public void listen(double x, double y, double width)
    {
        audio.setListener(x, y);
        audio.setSpatialRange(width / 2.0, width * 2.0);
    }

    /**
     * Play a sound everywhere.
     * 
     * @param cue The sound.
     */
    public void play(Cue cue)
    {
        audio.play(sounds.get(cue.getFile()), cue.getPriority());
    }

    /**
     * Play a sound at a place.
     * 
     * @param cue The sound.
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     */
    public void play(Cue cue, double x, double y)
    {
        audio.play(sounds.get(cue.getFile()), cue.getPriority(), place(x, y));
    }

    /**
     * Play what a component or a unit sounds like.
     * 
     * @param part The name of its picture.
     * @param x Its place, horizontally, in cells.
     * @param y Its place, vertically, in cells.
     */
    public void playPart(String part, double x, double y)
    {
        final ShortSound sound = parts.get(part);
        if (sound != null)
        {
            audio.play(sound, PART_PRIORITY, place(x, y));
        }
    }

    /**
     * Play the arc of what fights.
     * 
     * @param part The name of its picture.
     * @param x Its place, horizontally, in cells.
     * @param y Its place, vertically, in cells.
     */
    public void playArc(String part, double x, double y)
    {
        final ShortSound sound = arcs.get(part);
        if (sound != null)
        {
            audio.play(sound, ARC_PRIORITY, place(x, y));
        }
    }

    /**
     * Set how loud the buzz of the grid is.
     * 
     * @param gain The gain, from 0 for silence to 1.
     */
    public void hum(double gain)
    {
        if (gain <= 0.0)
        {
            silence();
        }
        else
        {
            hum.setGain(gain);
            if (!audio.isPlaying(buzzing))
            {
                buzzing = audio.play(hum, Audio.MAX_PRIORITY);
            }
        }
    }

    /**
     * Release the sounds.
     */
    @Override
    public void close()
    {
        silence();
        for (final ShortSound sound : sounds.values())
        {
            sound.release();
        }
        sounds.clear();
    }

    /**
     * Stop the buzz.
     */
    private void silence()
    {
        if (buzzing != AudioBackend.NO_VOICE)
        {
            audio.stop(buzzing);
            buzzing = AudioBackend.NO_VOICE;
        }
    }

    /**
     * Load a sound.
     * 
     * @param name Its name.
     * @param gain Its gain.
     * @return The sound.
     */
    private ShortSound load(String name, double gain)
    {
        final ShortSound sound = cache.load(key(name));
        sound.setGain(gain);
        sounds.put(name, sound);
        return sound;
    }

    /**
     * Load what a component or a unit sounds like.
     * 
     * @param part The name of its picture.
     * @param armed <code>true</code> if it arcs.
     */
    private void loadPart(String part, boolean armed)
    {
        parts.put(part, load(PART + part, PART_GAIN));
        if (armed)
        {
            arcs.put(part, load(ARC + part, ARC_GAIN));
        }
    }

    /**
     * Take the next place, with a pitch of its own.
     * 
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @return What makes the sound.
     */
    private SoundEmitter place(double x, double y)
    {
        next = (next + 1) % EMITTER_COUNT;
        final SoundEmitter emitter = emitters[next];
        emitter.setPosition(x, y);
        emitter.setPitch(Audio.NORMAL_PITCH + (2.0 * random.nextDouble() - 1.0) * PITCH);
        return emitter;
    }
}
