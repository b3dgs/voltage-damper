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
    SOLDERER("solderer", 100, 4.0, 400, 50, null),
    /** Extracts the copper of the chips of the device, and melts the dormant units of the enemy. */
    SMELTER("smelter", 125, 5.0, 400, 55, null),
    /** Fights at close range. */
    STATIC("static", 150, 5.0, 600, 70, new Weapon(1.6, 2, 5, 0.4)),
    /** Fights from afar. */
    ARC_CASTER("arc-caster", 200, 6.0, 800, 75, new Weapon(5.0, 4, 8, 1.0));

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
    /** The damage it takes before it is lost. */
    private final int life;
    /** What it fights with, <code>null</code> if it does not. */
    private final Weapon weapon;

    /**
     * Create the unit.
     * 
     * @param part The name of its picture.
     * @param cost Its cost in copper.
     * @param time The time to make it, in seconds.
     * @param draw The current it draws when it moves, works or fights, in milliamperes.
     * @param life The damage it takes before it is lost.
     * @param weapon What it fights with, <code>null</code> if it does not.
     */
    UnitKind(String part, int cost, double time, int draw, int life, Weapon weapon)
    {
        this.part = part;
        this.cost = cost;
        this.time = time;
        this.draw = draw;
        this.life = life;
        this.weapon = weapon;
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

    /**
     * Get the damage it takes before it is lost.
     * 
     * @return The life of a unit that is whole.
     */
    public int getLife()
    {
        return life;
    }

    /**
     * Get what it fights with.
     * 
     * @return The weapon, <code>null</code> if it does not fight.
     */
    public Weapon getWeapon()
    {
        return weapon;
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
