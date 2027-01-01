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
package com.b3dgs.voltagedamper.world;

import com.b3dgs.voltagedamper.power.PowerGrid;

/**
 * What an order is about, as one number: a footprint by its rank, or a unit by its own below {@link #NONE}.
 */
public final class Target
{
    /** Nothing. */
    public static final int NONE = PowerGrid.NONE;

    /**
     * Get the target that is a unit.
     * 
     * @param unit The rank of the unit.
     * @return The target.
     */
    public static int ofUnit(int unit)
    {
        return NONE - 1 - unit;
    }

    /**
     * Check if a target is a unit.
     * 
     * @param target The target.
     * @return <code>true</code> if it is, <code>false</code> for a footprint or nothing.
     */
    public static boolean isUnit(int target)
    {
        return target < NONE;
    }

    /**
     * Get the unit of a target that is one.
     * 
     * @param target The target.
     * @return The rank of the unit.
     */
    public static int getUnit(int target)
    {
        return NONE - 1 - target;
    }

    /**
     * Private constructor.
     */
    private Target()
    {
        throw new UnsupportedOperationException();
    }
}
