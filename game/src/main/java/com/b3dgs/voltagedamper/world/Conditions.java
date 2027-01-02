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

import com.b3dgs.voltagedamper.climate.Climate;
import com.b3dgs.voltagedamper.power.Layout;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.ComponentKind;

/**
 * What the components of both players do to the climate of the board, and what it does to them: the current warms the
 * board, a thermopile takes its heat, a hot place wears a component, and so does a humid one without power.
 */
final class Conditions
{
    /** The life a component loses for each degree over what it stands, in share per second. */
    static final double HEAT_WEAR = 0.000_25;
    /** The life a component without power loses on a humid footprint, in share per second. */
    static final double CORROSION = 0.002;
    /** The temperature from which a thermopile gives a current, in degrees Celsius. */
    static final double WARM = 35.0;
    /** The current a thermopile gives for each degree over it, in milliamperes. */
    static final int GAIN = 80;
    /** The most a thermopile gives, in milliamperes. */
    static final int MOST = 2_000;
    /** The current a thermopile gives goes by steps of this, in milliamperes. */
    private static final int TENTH = 100;
    /** The share of the heat around it that a thermopile takes, per second. */
    private static final double TAKEN = 0.05;
    /** How far around a resistor its heat goes at once, in cells. */
    private static final int AROUND = 2;
    /** The name of a light-emitting diode. */
    private static final String LED = ComponentKind.LED.getPart();

    /** What the board and the units are. */
    private final Terrain terrain;
    /** What each player has. */
    private final Colony[] colonies;
    /** Where the board is humid, to give it to the grids. */
    private final boolean[] humid;
    /** The damage of each component that is not a whole one yet. */
    private final double[] wears;
    /** The time before the next change, in seconds. */
    private double wait = Climate.BEAT;

    /**
     * Create the conditions.
     * 
     * @param terrain What the board and the units are.
     * @param colonies What each player has.
     */
    Conditions(Terrain terrain, Colony[] colonies)
    {
        super();
        this.terrain = terrain;
        this.colonies = colonies;
        humid = new boolean[terrain.getLayout().size()];
        wears = new double[humid.length];
        light();
        dampen();
    }

    /**
     * Update the climate and what it does.
     * 
     * @param stepSeconds The duration of the step in seconds.
     */
    void update(double stepSeconds)
    {
        wait -= stepSeconds;
        if (wait <= 0.0)
        {
            wait += Climate.BEAT;
            for (final Colony colony : colonies)
            {
                warm(colony);
            }
            terrain.getClimate().update();
            light();
            dampen();
            for (final Colony colony : colonies)
            {
                wear(colony);
            }
        }
    }

    /**
     * Warm the board with what a player runs, and take the heat its thermopiles turn into current.
     * 
     * @param colony What the player has.
     */
    private void warm(Colony colony)
    {
        final Climate climate = terrain.getClimate();
        final PowerGrid grid = colony.getGrid();
        for (int i = 0; i < grid.size(); i++)
        {
            final ComponentKind kind = grid.isPowered(i) ? grid.getKind(i) : null;
            int gain = 0;
            if (kind == ComponentKind.THERMOPILE)
            {
                final int reach = (int) kind.getReach();
                final double most = climate.cool(grid.getFootprint(i), reach, TAKEN * Climate.BEAT);
                gain = Math.min(MOST, (int) (Math.max(0.0, most - WARM) * GAIN) / TENTH * TENTH);
            }
            else if (kind != null)
            {
                final int margin = kind == ComponentKind.RESISTOR ? AROUND : 0;
                climate.warm(grid.getFootprint(i), margin, colony.getHeat(i, kind) * Climate.BEAT);
            }
            colony.setGain(i, gain);
        }
    }

    /**
     * Light what the powered light-emitting diodes reach, those of the device too.
     */
    private void light()
    {
        final Layout layout = terrain.getLayout();
        for (int i = 0; i < layout.size(); i++)
        {
            boolean powered = false;
            for (final Colony colony : colonies)
            {
                powered |= colony.getGrid().isPowered(i);
            }
            terrain.getClimate().light(i, powered && LED.equals(layout.getPart(i)));
        }
    }

    /**
     * Tell the grids where the board is humid.
     */
    private void dampen()
    {
        for (int i = 0; i < humid.length; i++)
        {
            humid[i] = terrain.getClimate().isHumid(terrain.getLayout().getFootprint(i));
        }
        for (final Colony colony : colonies)
        {
            colony.getGrid().dampen(humid);
        }
    }

    /**
     * Wear the components of a player.
     * 
     * @param colony What the player has.
     */
    private void wear(Colony colony)
    {
        final PowerGrid grid = colony.getGrid();
        for (int i = 0; i < grid.size(); i++)
        {
            final ComponentKind kind = grid.getKind(i);
            if (kind != null)
            {
                wears[i] += getWear(grid, i, kind) * kind.getLife() * Climate.BEAT;
                final int damage = (int) wears[i];
                wears[i] -= damage;
                colony.getBreaker().wear(i, kind, damage);
            }
            else if (grid.isEmpty(i))
            {
                wears[i] = 0.0;
            }
        }
    }

    /**
     * Get what a component loses of its life.
     * 
     * @param grid The grid of its player.
     * @param footprint Its footprint.
     * @param kind The component.
     * @return The share lost per second.
     */
    private double getWear(PowerGrid grid, int footprint, ComponentKind kind)
    {
        final double over = terrain.getClimate().getTemperature(grid.getFootprint(footprint)) - Climate.HOT;
        final double heat = over > 0.0 && !kind.isHeatproof() ? over * HEAT_WEAR : 0.0;
        return heat + (grid.isPowered(footprint) || !humid[footprint] ? 0.0 : CORROSION);
    }
}
