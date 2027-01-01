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
package com.b3dgs.voltagedamper.roster;

/**
 * What the player pays copper for.
 */
public interface Buildable
{
    /**
     * Get the name of its picture, which is the end of the key of its text too.
     * 
     * @return The name.
     */
    String getPart();

    /**
     * Get what it costs.
     * 
     * @return The cost in copper.
     */
    int getCost();

    /**
     * Get the time of work it takes.
     * 
     * @return The time in seconds.
     */
    double getTime();

    /**
     * Get the current it draws while it works.
     * 
     * @return The current in milliamperes.
     */
    int getDraw();
}
