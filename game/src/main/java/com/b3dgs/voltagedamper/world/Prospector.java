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

import java.util.List;

import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.UnitKind;

/**
 * The two modes of the Smelters of a player. In the automatic one, a Smelter without order goes by itself to the
 * nearest copper that has a free place in the field, then to the next one once it is empty. In the manual one, each
 * Smelter waits for an order. A Smelter that was ordered somewhere stays there in both.
 */
public final class Prospector
{
    /** The time between two searches, in seconds. */
    static final double PERIOD = 0.5;

    /** What the player has. */
    private final Colony colony;
    /** What both players share. */
    private final Terrain terrain;
    /** <code>true</code> in the automatic mode. */
    private boolean automatic;
    /** The time before the next search, in seconds. */
    private double wait;

    /**
     * Create the modes, the manual one first.
     * 
     * @param colony What the player has.
     * @param terrain What both players share.
     */
    Prospector(Colony colony, Terrain terrain)
    {
        super();
        this.colony = colony;
        this.terrain = terrain;
    }

    /**
     * Change the mode of all the Smelters. The automatic one frees those that stay where they were sent, the manual one
     * leaves each at the work it found.
     * 
     * @param automatic <code>true</code> for the automatic mode, <code>false</code> for the manual one.
     */
    public void setAutomatic(boolean automatic)
    {
        if (automatic != this.automatic)
        {
            this.automatic = automatic;
            wait = 0.0;
            final List<Unit> units = terrain.getUnits();
            for (int i = 0; i < units.size(); i++)
            {
                final Unit unit = units.get(i);
                if (isSmelter(unit))
                {
                    final boolean works = unit.getTarget() != Target.NONE;
                    unit.setOrdered(works && (unit.isOrdered() || !automatic));
                }
            }
        }
    }

    /**
     * Check the mode of the Smelters.
     * 
     * @return <code>true</code> in the automatic mode, <code>false</code> in the manual one.
     */
    public boolean isAutomatic()
    {
        return automatic;
    }

    /**
     * Send the Smelters without order to copper, from time to time.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    void update(double stepSeconds)
    {
        wait -= stepSeconds;
        if (automatic && wait <= 0.0)
        {
            wait = PERIOD;
            final List<Unit> units = terrain.getUnits();
            for (int i = 0; i < units.size(); i++)
            {
                final Unit unit = units.get(i);
                final boolean free = unit.getTarget() == Target.NONE && !unit.isOrdered();
                if (free && isSmelter(unit) && colony.isObeying(unit))
                {
                    send(unit, i);
                }
            }
        }
    }

    /**
     * Send a Smelter to the nearest copper.
     * 
     * @param unit The Smelter.
     * @param rank Its rank.
     */
    private void send(Unit unit, int rank)
    {
        final int footprint = terrain.findCopper(unit, Colony.BESIDE, colony.getGrid());
        if (footprint != PowerGrid.NONE && colony.work(rank, footprint))
        {
            unit.setOrdered(false);
        }
    }

    /**
     * Check if a unit is a Smelter of the player.
     * 
     * @param unit The unit.
     * @return <code>true</code> if it is.
     */
    private boolean isSmelter(Unit unit)
    {
        return unit.getSide() == colony.getSide() && unit.getKind() == UnitKind.SMELTER && !unit.isLost();
    }
}
