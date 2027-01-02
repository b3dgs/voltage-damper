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
package com.b3dgs.voltagedamper.menu;

import com.b3dgs.voltagedamper.audio.Cue;
import com.b3dgs.voltagedamper.save.Settings;

/**
 * What the menus ask of the game.
 */
public interface MenuHost
{
    /**
     * Start a match on the board of the settings.
     */
    void play();

    /**
     * Go on with the match that is stopped.
     */
    default void resume()
    {
        // It goes on by itself once the menu is closed
    }

    /**
     * Start the match again from its beginning.
     */
    void restart();

    /**
     * Leave the match for the title.
     */
    void leave();

    /**
     * End the game.
     */
    void quit();

    /**
     * Take what the player chose.
     * 
     * @param settings What it chose.
     */
    void apply(Settings settings);

    /**
     * Play a sound of the menus.
     * 
     * @param cue The sound.
     */
    void play(Cue cue);
}
