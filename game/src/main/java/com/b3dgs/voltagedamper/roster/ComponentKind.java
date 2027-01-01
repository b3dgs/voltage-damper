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

import com.b3dgs.voltagedamper.board.FootprintSize;

/**
 * The components the player builds.
 */
public enum ComponentKind implements Buildable
{
    /** Diverts a source and gives a large field. */
    TRANSFORMER("transformer", FootprintSize.LARGE, 700, 10.0, 12_000, 0, 15.0, 3_000),
    /** Extends the field. */
    RELAY("diode", FootprintSize.SMALL, 50, 3.0, 0, 200, 5.0, 200),
    /** Ends a section of the grid: an overload on one side of it leaves the other one on. */
    FUSE("fuse", FootprintSize.SMALL, 50, 3.0, 0, 0, 0.0, 100),
    /** Makes the units. */
    MICROPROCESSOR("microprocessor", FootprintSize.LARGE, 600, 8.0, 0, 2_000, 0.0, 900),
    /** Defends the place around it: it arcs at the nearest enemy, and draws its current only then. */
    SPARK_GAP("spark-gap", FootprintSize.MEDIUM, 250, 6.0, 0, 2_000, 0.0, 400);

    /** What a spark gap arcs with. */
    private static final Weapon ARC = new Weapon(6.0, 8, 14, 0.8);

    /** The components, in order. */
    private static final ComponentKind[] KINDS = values();

    /** The name of its picture. */
    private final String part;
    /** The footprint it takes. */
    private final FootprintSize size;
    /** Its cost in copper. */
    private final int cost;
    /** The time to solder it, in seconds. */
    private final double time;
    /** The current it gives once powered, in milliamperes. */
    private final int supply;
    /** The current it draws while it works, in milliamperes. */
    private final int draw;
    /** The radius of its field, in cells. */
    private final double radius;
    /** The damage it takes before it is lost. */
    private final int life;

    /**
     * Create the component.
     * 
     * @param part The name of its picture.
     * @param size The footprint it takes.
     * @param cost Its cost in copper.
     * @param time The time to solder it, in seconds.
     * @param supply The current it gives once powered, in milliamperes.
     * @param draw The current it draws while it works, in milliamperes.
     * @param radius The radius of its field, in cells, 0 for none.
     * @param life The damage it takes before it is lost.
     */
    ComponentKind(String part, FootprintSize size, int cost, double time, int supply, int draw, double radius, int life)
    {
        this.part = part;
        this.size = size;
        this.cost = cost;
        this.time = time;
        this.supply = supply;
        this.draw = draw;
        this.radius = radius;
        this.life = life;
    }

    /**
     * Get the component of a name.
     * 
     * @param part The name of its picture.
     * @return The component.
     * @throws IllegalArgumentException If the player builds none of this name.
     */
    public static ComponentKind of(String part)
    {
        for (final ComponentKind kind : KINDS)
        {
            if (kind.part.equals(part))
            {
                return kind;
            }
        }
        throw new IllegalArgumentException("Not a component of the player: " + part);
    }

    /**
     * Get the footprint it takes.
     * 
     * @return The size.
     */
    public FootprintSize getSize()
    {
        return size;
    }

    /**
     * Get the current it gives once powered.
     * 
     * @return The current in milliamperes, 0 for none.
     */
    public int getSupply()
    {
        return supply;
    }

    /**
     * Get the radius of the field it gives once powered.
     * 
     * @return The radius in cells, 0 for none.
     */
    public double getRadius()
    {
        return radius;
    }

    /**
     * Get the damage it takes before it is lost.
     * 
     * @return The life of a component that is whole.
     */
    public int getLife()
    {
        return life;
    }

    /**
     * Get what it arcs with.
     * 
     * @return The weapon, <code>null</code> if it does not fight.
     */
    public Weapon getWeapon()
    {
        return this == SPARK_GAP ? ARC : null;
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
