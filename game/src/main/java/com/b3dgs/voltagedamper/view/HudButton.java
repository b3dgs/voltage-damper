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
package com.b3dgs.voltagedamper.view;

/**
 * The buttons of the interface over the board. Each one has a name and a line that says what it does, which its tip
 * shows.
 */
public enum HudButton
{
    /** Stops the match and opens its menu. */
    MENU("menu"),
    /** Selects all the units that fight. */
    ARMY("army"),
    /** Changes the mode of the Smelters, automatic or manual. */
    SMELTERS("smelters"),
    /** Arms again what an overload tripped. */
    RESET("reset");

    /** The end of the keys of its texts. */
    private final String text;

    /**
     * Create the button.
     * 
     * @param text The end of the keys of its texts.
     */
    HudButton(String text)
    {
        this.text = text;
    }

    /**
     * Get the end of the keys of its texts.
     * 
     * @return The end of the keys.
     */
    public String getText()
    {
        return text;
    }
}
