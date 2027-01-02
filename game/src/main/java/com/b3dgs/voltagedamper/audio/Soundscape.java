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
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.voltagedamper.save.Settings;
import com.b3dgs.voltagedamper.view.BoardView;
import com.b3dgs.voltagedamper.view.Marks;
import com.b3dgs.voltagedamper.world.World;

/**
 * All that the player hears, loaded until {@link #close()}: the music and the sounds of the match that is followed.
 */
public final class Soundscape implements AutoCloseable
{
    /** How much of the drum is heard under the title. */
    private static final double TITLE_DRIVE = 0.45;

    /** What plays the sounds. */
    private final Speaker speaker;
    /** The music. */
    private final Music music;
    /** What listens to the match, <code>null</code> while none is followed. */
    private Ear ear;

    /**
     * Load the sounds and start the music.
     * 
     * @param resources The game resources.
     * @param audio The sounds of the engine.
     * @throws com.b3dgs.lionengine.audio.AudioDecodingException If a file is not a sound.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file cannot be read.
     */
    public Soundscape(Resources resources, Audio audio)
    {
        super();
        speaker = new Speaker(resources, audio);
        music = new Music(resources, audio);
    }

    /**
     * Set the volumes.
     * 
     * @param settings What the player chose.
     */
    public void apply(Settings settings)
    {
        speaker.setVolume(settings.effects());
        music.setVolume(settings.music());
    }

    /**
     * Follow a match from now.
     * 
     * @param world The match.
     * @param marks What the player points at.
     */
    public void follow(World world, Marks marks)
    {
        ear = new Ear(speaker, world, marks);
    }

    /**
     * Follow no match: the title shows.
     */
    public void leave()
    {
        ear = null;
        speaker.hum(0.0);
    }

    /**
     * Get the sounds.
     * 
     * @return What plays them.
     */
    public Speaker getSpeaker()
    {
        return speaker;
    }

    /**
     * Get the music.
     * 
     * @return The music.
     */
    public Music getMusic()
    {
        return music;
    }

    /**
     * Advance by one fixed step.
     * 
     * @param view The view, whose center hears.
     * @param paused <code>true</code> while the match is stopped.
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(BoardView view, boolean paused, double stepSeconds)
    {
        if (paused)
        {
            music.muffle();
        }
        else
        {
            music.clear();
        }
        if (ear == null)
        {
            music.update(TITLE_DRIVE, 0.0, stepSeconds);
        }
        else if (paused)
        {
            speaker.hum(0.0);
            music.update(0.0, 0.0, stepSeconds);
        }
        else
        {
            ear.update(view, stepSeconds);
            music.update(ear.getDrive(), ear.getFight(), stepSeconds);
        }
    }

    /**
     * Stop the music and release the sounds.
     */
    @Override
    public void close()
    {
        ear = null;
        music.close();
        speaker.close();
    }
}
