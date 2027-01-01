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

import java.util.Arrays;

import com.b3dgs.voltagedamper.world.Unit;
import com.b3dgs.voltagedamper.world.World;

/**
 * The units the player has selected, which take its orders together.
 */
public final class Selection
{
    /** The units there is room for at first. */
    private static final int ROOM = 32;

    /** The ranks of the units, in the order they were added. */
    private int[] units = new int[ROOM];
    /** The number of units. */
    private int count;

    /**
     * Create the selection, empty.
     */
    Selection()
    {
        super();
    }

    /**
     * Select nothing.
     */
    public void clear()
    {
        count = 0;
    }

    /**
     * Add a unit, if it is not selected yet.
     * 
     * @param unit The rank of the unit.
     */
    public void add(int unit)
    {
        if (!contains(unit))
        {
            if (count == units.length)
            {
                units = Arrays.copyOf(units, 2 * count);
            }
            units[count] = unit;
            count++;
        }
    }

    /**
     * Take the units that are lost away.
     * 
     * @param world The match.
     */
    public void update(World world)
    {
        int kept = 0;
        for (int i = 0; i < count; i++)
        {
            if (!world.getUnit(units[i]).isLost())
            {
                units[kept] = units[i];
                kept++;
            }
        }
        count = kept;
    }

    /**
     * Check if a unit is selected.
     * 
     * @param unit The rank of the unit.
     * @return <code>true</code> if it is.
     */
    public boolean contains(int unit)
    {
        boolean found = false;
        for (int i = 0; i < count && !found; i++)
        {
            found = units[i] == unit;
        }
        return found;
    }

    /**
     * Check if a unit that fights is selected.
     * 
     * @param world The match.
     * @return <code>true</code> if one is.
     */
    public boolean hasFighter(World world)
    {
        boolean found = false;
        for (int i = 0; i < count && !found; i++)
        {
            final Unit unit = world.getUnit(units[i]);
            found = unit.getFight() != null;
        }
        return found;
    }

    /**
     * Get the number of units.
     * 
     * @return The count.
     */
    public int size()
    {
        return count;
    }

    /**
     * Get a unit.
     * 
     * @param rank Its rank in the selection.
     * @return The rank of the unit in the match.
     */
    public int get(int rank)
    {
        return units[rank];
    }
}
