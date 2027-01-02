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
    TRANSFORMER("transformer", FootprintSize.LARGE, 700, 10.0, 0, 15.0, 3_000, 260),
    /** Extends the field. */
    RELAY("diode", FootprintSize.SMALL, 50, 3.0, 200, 5.0, 200, 4),
    /** Ends a section of the grid: an overload on one side of it leaves the other one on. */
    FUSE("fuse", FootprintSize.SMALL, 50, 3.0, 0, 0.0, 100, 0),
    /** Makes the units. */
    MICROPROCESSOR("microprocessor", FootprintSize.LARGE, 600, 8.0, 2_000, 0.0, 900, 130),
    /** Defends the place around it: it arcs at the nearest enemy, and draws its current only then. */
    SPARK_GAP("spark-gap", FootprintSize.MEDIUM, 250, 6.0, 2_000, 6.0, 400, 100),
    /** Turns current into heat, and stops the short circuits around it. */
    RESISTOR("resistor", FootprintSize.SMALL, 250, 4.0, 2_500, 5.0, 250, 400),
    /** Shows the heat around it. */
    THERMISTOR("thermistor", FootprintSize.SMALL, 100, 3.0, 200, 5.0, 150, 0),
    /** Lights the board around it. */
    LED("led", FootprintSize.SMALL, 75, 3.0, 200, 4.0, 100, 8),
    /** Makes an overclock around it faster. */
    CRYSTAL("crystal", FootprintSize.SMALL, 150, 3.0, 500, 5.0, 150, 10),
    /** Turns the heat around it into current. */
    THERMOPILE("thermopile", FootprintSize.MEDIUM, 300, 6.0, 0, 3.0, 400, 0),
    /** Restores the voltage around it. */
    TRANSISTOR("transistor", FootprintSize.MEDIUM, 200, 5.0, 500, 5.0, 200, 30),
    /** Holds the current of a short peak. */
    CAPACITOR("capacitor", FootprintSize.MEDIUM, 350, 5.0, 0, 0.0, 250, 0),
    /** Holds some seconds of current. */
    SUPERCAPACITOR("supercapacitor", FootprintSize.MEDIUM, 400, 6.0, 0, 0.0, 300, 0),
    /** Weakens the arcs of the enemy around it. */
    COIL("coil", FootprintSize.MEDIUM, 500, 8.0, 3_000, 8.0, 500, 110),
    /** Researches the upgrades of the units. */
    CHIPSET("chipset", FootprintSize.LARGE, 500, 8.0, 1_500, 0.0, 800, 100);

    /** The current of a Transformer, in milliamperes. */
    private static final int SUPPLY = 12_000;
    /** What a capacitor holds. */
    private static final Storage PEAK = new Storage(3_000, 1.0, 1_500);
    /** What a supercapacitor holds. */
    private static final Storage STOCK = new Storage(5_000, 5.0, 1_000);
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
    /** The current it draws while it works, in milliamperes. */
    private final int draw;
    /** How far it acts, in cells. */
    private final double reach;
    /** The damage it takes before it is lost. */
    private final int life;
    /** The heat it gives while it works, in degrees times cells per second. */
    private final int heat;

    /**
     * Create the component.
     * 
     * @param part The name of its picture.
     * @param size The footprint it takes.
     * @param cost Its cost in copper.
     * @param time The time to solder it, in seconds.
     * @param draw The current it draws while it works, in milliamperes.
     * @param reach How far it acts, in cells, 0 for what acts on its grid only.
     * @param life The damage it takes before it is lost.
     * @param heat The heat it gives while it works, in degrees times cells per second.
     */
    ComponentKind(String part, FootprintSize size, int cost, double time, int draw, double reach, int life, int heat)
    {
        this.part = part;
        this.size = size;
        this.cost = cost;
        this.time = time;
        this.draw = draw;
        this.reach = reach;
        this.life = life;
        this.heat = heat;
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
     * Get the current it gives by itself once powered.
     * 
     * @return The current in milliamperes, 0 for none.
     */
    public int getSupply()
    {
        return this == TRANSFORMER ? SUPPLY : 0;
    }

    /**
     * Get the radius of the field it gives once powered.
     * 
     * @return The radius in cells, 0 for none.
     */
    public double getRadius()
    {
        return this == TRANSFORMER || this == RELAY ? reach : 0.0;
    }

    /**
     * Get how far it acts once powered: its field, what it arcs at, or what it changes around it.
     * 
     * @return The distance in cells, 0 for what acts on its grid only.
     */
    public double getReach()
    {
        return reach;
    }

    /**
     * Get the heat it gives while it draws its current, or all its supply is taken. The heat follows the square of the
     * current.
     * 
     * @return The heat in degrees times cells per second.
     */
    public int getHeat()
    {
        return heat;
    }

    /**
     * Check if it is made for the heat, which then does not wear it.
     * 
     * @return <code>true</code> if it is.
     */
    public boolean isHeatproof()
    {
        return this == RESISTOR || this == THERMISTOR || this == THERMOPILE;
    }

    /**
     * Get the current it holds.
     * 
     * @return What it holds, <code>null</code> for none.
     */
    public Storage getStorage()
    {
        return switch (this)
        {
            case CAPACITOR -> PEAK;
            case SUPERCAPACITOR -> STOCK;
            default -> null;
        };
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
