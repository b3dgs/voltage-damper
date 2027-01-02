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

/**
 * The sounds that belong to no component nor unit, each in its own file.
 */
public enum Cue
{
    /** A Solderer works. */
    SOLDER("solder", 0.55, 20, false),
    /** A Smelter extracts copper. */
    EXTRACT("extract", 0.55, 20, false),
    /** A Smelter melts a dormant unit of the enemy. */
    SALVAGE("salvage", 0.6, 25, false),
    /** A unit is lost. */
    LOST_UNIT("lost-unit", 0.8, 60, false),
    /** A component is lost. */
    LOST_PART("lost-part", 1.0, 75, false),
    /** An overload trips a section of the player. */
    TRIP("trip", 1.0, 100, true),
    /** The player arms again what tripped. */
    RESET("reset", 0.9, 90, true),
    /** The current of the player comes near its supply. */
    ALERT("alert", 0.6, 85, true),
    /** The player gives an order. */
    ORDER("order", 0.4, 70, true),
    /** An order is refused. */
    REFUSE("refuse", 0.55, 80, true),
    /** The player wins. */
    VICTORY("victory", 1.0, 100, true),
    /** The player loses. */
    DEFEAT("defeat", 1.0, 100, true),
    /** The choice of a menu changes. */
    FOCUS("focus", 0.3, 70, true),
    /** A choice of a menu is taken. */
    CHOOSE("choose", 0.5, 80, true),
    /** A page of a menu is left. */
    BACK("back", 0.45, 80, true);

    /** The name of its file. */
    private final String file;
    /** Its gain. */
    private final double gain;
    /** Its priority when too many sounds play. */
    private final int priority;
    /** <code>true</code> if it has no place on the board. */
    private final boolean plain;

    /**
     * Create a sound.
     * 
     * @param file The name of its file.
     * @param gain Its gain, from 0 to 1.
     * @param priority Its priority, from 0 to 100.
     * @param plain <code>true</code> if it has no place on the board.
     */
    Cue(String file, double gain, int priority, boolean plain)
    {
        this.file = file;
        this.gain = gain;
        this.priority = priority;
        this.plain = plain;
    }

    /**
     * Get the name of its file.
     * 
     * @return The name, without folder nor extension.
     */
    public String getFile()
    {
        return file;
    }

    /**
     * Get its gain.
     * 
     * @return The gain, from 0 to 1.
     */
    public double getGain()
    {
        return gain;
    }

    /**
     * Get its priority when too many sounds play.
     * 
     * @return The priority, from 0 to 100.
     */
    public int getPriority()
    {
        return priority;
    }

    /**
     * Check if it has no place on the board.
     * 
     * @return <code>true</code> if it is heard the same wherever the player looks.
     */
    public boolean isPlain()
    {
        return plain;
    }
}
