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
 * The units the player makes.
 */
public enum UnitKind implements Buildable
{
    /** Builds the components. */
    SOLDERER("solderer", 100, 4.0, 100),
    /** Extracts the copper of the chips of the device. */
    SMELTER("smelter", 125, 5.0, 100);

    /** The share of its current a unit still draws at rest: one part in this. */
    private static final int REST = 4;
    /** The units, in order. */
    private static final UnitKind[] KINDS = values();

    /** The name of its picture. */
    private final String part;
    /** Its cost in copper. */
    private final int cost;
    /** The time to make it, in seconds. */
    private final double time;
    /** The current it draws when it moves or works, in milliamperes. */
    private final int draw;

    /**
     * Create the unit.
     * 
     * @param part The name of its picture.
     * @param cost Its cost in copper.
     * @param time The time to make it, in seconds.
     * @param draw The current it draws when it moves or works, in milliamperes.
     */
    UnitKind(String part, int cost, double time, int draw)
    {
        this.part = part;
        this.cost = cost;
        this.time = time;
        this.draw = draw;
    }

    /**
     * Get the unit of a name.
     * 
     * @param part The name of its picture.
     * @return The unit.
     * @throws IllegalArgumentException If there is none of this name.
     */
    public static UnitKind of(String part)
    {
        for (final UnitKind kind : KINDS)
        {
            if (kind.part.equals(part))
            {
                return kind;
            }
        }
        throw new IllegalArgumentException("Unknown unit: " + part);
    }

    /**
     * Get the current the unit draws at rest.
     * 
     * @return The current in milliamperes.
     */
    public int getRestDraw()
    {
        return draw / REST;
    }

    @Override
    public String getPart()
    {
        return part;
    }

    @Override
    public int getCost()
    {
        return cost;
    }

    @Override
    public double getTime()
    {
        return time;
    }

    @Override
    public int getDraw()
    {
        return draw;
    }
}
