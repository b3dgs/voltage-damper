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

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.voltagedamper.save.Settings;

/**
 * The music: three layers of the same tempo, which play together without end, started at the same time. The calm one
 * is always heard, the drum comes with the current and the lead with the fights.
 */
public final class Music implements AutoCloseable
{
    /** Folder of the music. */
    public static final String FOLDER = "music";
    /** Gain of the calm layer. */
    private static final double AMBIENT_GAIN = 0.8;
    /** Gain of the drum. */
    private static final double DRIVE_GAIN = 0.75;
    /** Gain of the lead. */
    private static final double FIGHT_GAIN = 0.8;
    /** What a gain changes by in one second. */
    private static final double EASE = 0.5;
    /** The highest frequency heard under a menu, in hertz. */
    private static final double MUFFLED = 700.0;

    /** The sounds of the engine. */
    private final Audio audio;
    /** The calm layer. */
    private final LongSound ambient;
    /** The drum and the bass. */
    private final LongSound drive;
    /** The lead. */
    private final LongSound fight;
    /** How much of the drum is heard, from 0 to 1. */
    private double driving;
    /** How much of the lead is heard, from 0 to 1. */
    private double fighting;

    /**
     * Get the file of a layer.
     * 
     * @param name Its name.
     * @return The file.
     */
    public static ResourceKey key(String name)
    {
        return new ResourceKey(FOLDER + "/" + name + ".wav");
    }

    /**
     * Get the next value of a layer on its way to another one.
     * 
     * @param value The value.
     * @param wanted The value it goes to.
     * @param change The most it changes.
     * @return The next value.
     */
    private static double ease(double value, double wanted, double change)
    {
        return value < wanted ? Math.min(wanted, value + change) : Math.max(wanted, value - change);
    }

    /**
     * Load the music and start it, the calm layer alone.
     * 
     * @param resources The game resources.
     * @param audio The sounds of the engine.
     * @throws com.b3dgs.lionengine.audio.AudioDecodingException If a file is not a sound.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file cannot be read.
     */
    public Music(Resources resources, Audio audio)
    {
        super();
        this.audio = audio;
        final LongSoundLoader loader = new LongSoundLoader(resources);
        ambient = load(loader, "ambient", AMBIENT_GAIN);
        drive = load(loader, "drive", 0.0);
        fight = load(loader, "fight", 0.0);
        audio.play(ambient);
        audio.play(drive);
        audio.play(fight);
    }

    /**
     * Load a layer.
     * 
     * @param loader What loads it.
     * @param name Its name.
     * @param gain Its gain.
     * @return The layer.
     */
    private static LongSound load(LongSoundLoader loader, String name, double gain)
    {
        final LongSound layer = loader.decode(key(name));
        layer.setLooping(true);
        layer.setGain(gain);
        layer.prepare();
        return layer;
    }

    /**
     * Set the volume of the music.
     * 
     * @param volume The volume, from 0 to {@link Settings#VOLUMES}.
     */
    public void setVolume(int volume)
    {
        audio.getGroup(MixerGroup.MUSIC).setGain(Speaker.toGain(volume));
    }

    /**
     * Muffle the music, as behind a door, while the match is stopped.
     */
    public void muffle()
    {
        audio.getGroup(MixerGroup.MUSIC).setLowPass(MUFFLED);
    }

    /**
     * Hear the music as it is again.
     */
    public void clear()
    {
        audio.getGroup(MixerGroup.MUSIC).setLowPass(Audio.NO_LOW_PASS);
    }

    /**
     * Bring the layers closer to what the match asks, for one fixed step.
     * 
     * @param current How much of the drum is wanted, from 0 to 1.
     * @param arcs How much of the lead is wanted, from 0 to 1.
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(double current, double arcs, double stepSeconds)
    {
        driving = ease(driving, current, EASE * stepSeconds);
        fighting = ease(fighting, arcs, EASE * stepSeconds);
        drive.setGain(driving * DRIVE_GAIN);
        fight.setGain(fighting * FIGHT_GAIN);
    }

    /**
     * Get how much of the drum is heard.
     * 
     * @return The share, from 0 to 1.
     */
    public double getDriving()
    {
        return driving;
    }

    /**
     * Get how much of the lead is heard.
     * 
     * @return The share, from 0 to 1.
     */
    public double getFighting()
    {
        return fighting;
    }

    /**
     * Stop the music and release it.
     */
    @Override
    public void close()
    {
        ambient.release();
        drive.release();
        fight.release();
    }
}
