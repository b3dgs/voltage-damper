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
 * What a Chipset researches, once for all the units of its player.
 */
public enum Upgrade implements Buildable
{
    /** The units charge where the board is lit, out of the field too. */
    PHOTOCELLS("photocells", 300, 20.0, 1_500);

    /** The name of its picture. */
    private final String part;
    /** Its cost in copper. */
    private final int cost;
    /** The time to research it, in seconds. */
    private final double time;
    /** The current its Chipset draws, in milliamperes. */
    private final int draw;

    /**
     * Create the upgrade.
     * 
     * @param part The name of its picture.
     * @param cost Its cost in copper.
     * @param time The time to research it, in seconds.
     * @param draw The current its Chipset draws, in milliamperes.
     */
    Upgrade(String part, int cost, double time, int draw)
    {
        this.part = part;
        this.cost = cost;
        this.time = time;
        this.draw = draw;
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
