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
 * What the player asks of a component that makes something, for nothing but current and heat.
 */
public enum Boost implements Buildable
{
    /** It works faster for a time, and draws as many times more. */
    OVERCLOCK("overclock", 5.0);

    /** The name of its picture. */
    private final String part;
    /** The time it lasts, in seconds. */
    private final double time;

    /**
     * Create the boost.
     * 
     * @param part The name of its picture.
     * @param time The time it lasts, in seconds.
     */
    Boost(String part, double time)
    {
        this.part = part;
        this.time = time;
    }

    @Override
    public String getPart()
    {
        return part;
    }

    @Override
    public int getCost()
    {
        return 0;
    }

    @Override
    public double getTime()
    {
        return time;
    }

    @Override
    public int getDraw()
    {
        return 0;
    }
}
