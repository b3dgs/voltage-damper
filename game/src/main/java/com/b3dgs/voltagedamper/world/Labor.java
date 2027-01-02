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

import com.b3dgs.voltagedamper.roster.UnitKind;

/**
 * The work of the units: a Solderer solders a component, a Smelter extracts copper or melts a dormant unit of the
 * enemy.
 */
final class Labor
{
    /** The time a Smelter takes to melt a unit, in seconds. */
    static final double MELT_TIME = 3.0;
    /** The share of its cost a unit that is melted gives: one part in this. */
    static final int SALVAGE = 2;

    /** What both players share. */
    private final Terrain terrain;

    /**
     * Create the work.
     * 
     * @param terrain What both players share.
     */
    Labor(Terrain terrain)
    {
        super();
        this.terrain = terrain;
    }

    /**
     * Work with a unit for one step, once it is beside its work.
     * 
     * @param colony What its player has.
     * @param unit The unit.
     * @param stepSeconds The duration of the step, in seconds.
     * @return <code>true</code> if it works.
     */
    boolean work(Colony colony, Unit unit, double stepSeconds)
    {
        final int target = unit.getTarget();
        final boolean arrived = target != Target.NONE && !unit.isMoving();
        final boolean ready = arrived
                              && colony.hasWork(unit, target)
                              && terrain.getDistance(target, unit.getX(), unit.getY()) <= Colony.BESIDE;
        final boolean works = ready && (unit.getKind() == UnitKind.SOLDERER || unit.isControlled());
        if (arrived && !ready)
        {
            colony.assign(unit, Target.NONE);
        }
        if (works)
        {
            unit.face(terrain.getX(target), terrain.getY(target));
            apply(colony, unit, target, stepSeconds);
        }
        return works;
    }

    /**
     * Do the work of a unit for one step.
     * 
     * @param colony What its player has.
     * @param unit The unit.
     * @param target What it works on.
     * @param stepSeconds The duration of the step, in seconds.
     */
    private void apply(Colony colony, Unit unit, int target, double stepSeconds)
    {
        if (unit.getKind() == UnitKind.SOLDERER)
        {
            solder(colony, target, stepSeconds);
        }
        else if (Target.isUnit(target))
        {
            melt(colony, unit, terrain.getUnits().get(Target.getUnit(target)), stepSeconds);
        }
        else if (unit.beat(stepSeconds, World.EXTRACT_TIME))
        {
            colony.collect(terrain.extract(target, World.EXTRACTED));
        }
    }

    /**
     * Solder a component for one step.
     * 
     * @param colony What its player has.
     * @param footprint Its footprint.
     * @param stepSeconds The duration of the step, in seconds.
     */
    private void solder(Colony colony, int footprint, double stepSeconds)
    {
        final Site site = terrain.getSite(footprint);
        if (site.work(stepSeconds))
        {
            terrain.setSite(footprint, null);
            colony.place(footprint, site.getKind());
        }
    }

    /**
     * Melt a dormant unit of the enemy for one step. At the end it is lost, and gives half of its copper.
     * 
     * @param colony What the player of the Smelter has.
     * @param unit The Smelter.
     * @param melted The unit.
     * @param stepSeconds The duration of the step, in seconds.
     */
    private static void melt(Colony colony, Unit unit, Unit melted, double stepSeconds)
    {
        if (unit.beat(stepSeconds, MELT_TIME))
        {
            melted.lose();
            colony.earn(melted.getKind().getCost() / SALVAGE);
        }
    }
}
