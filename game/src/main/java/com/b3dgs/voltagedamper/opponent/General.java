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
package com.b3dgs.voltagedamper.opponent;

import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.power.Layout;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.world.Colony;
import com.b3dgs.voltagedamper.world.Target;
import com.b3dgs.voltagedamper.world.Unit;
import com.b3dgs.voltagedamper.world.World;

/**
 * The fights of the computer: its units gather in front of its Transformer, go for what comes in its field, and leave
 * in waves, each one larger than the last, in turn to what the enemy has the nearest and to its Transformer.
 */
final class General
{
    /** The units of the first wave. */
    private static final int WAVE = 4;
    /** The units each wave has more than the last one. */
    private static final int GROWTH = 2;
    /** The most units a wave waits for. */
    private static final int MOST = 14;
    /** How far in front of its Transformer the units gather, in cells. */
    private static final double FRONT = 6.0;
    /** How far from there a unit can be, in cells. */
    private static final double AROUND = 4.0;

    /** What it knows. */
    private final Survey survey;
    /** The match. */
    private final World world;
    /** What it has. */
    private final Colony colony;
    /** The enemy. */
    private final Side enemy;
    /** The number of waves that left. */
    private int waves;

    /**
     * Create the fights.
     * 
     * @param survey What the computer knows.
     */
    General(Survey survey)
    {
        super();
        this.survey = survey;
        world = survey.getWorld();
        colony = survey.getColony();
        enemy = survey.getSide().getOther();
    }

    /**
     * Give the orders of one thought.
     * 
     * @param stuck <code>true</code> if no more units come: those there are leave without waiting for others.
     */
    void think(boolean stuck)
    {
        final int intruder = findIntruder();
        final int transformer = survey.find(enemy, ComponentKind.TRANSFORMER);
        if (intruder != World.NONE)
        {
            send(Target.ofUnit(intruder));
        }
        else if (transformer != PowerGrid.NONE && count() >= (stuck ? 1 : getWave()))
        {
            send(waves % 2 == 0 ? findNearest(transformer) : transformer);
            waves++;
        }
        else if (transformer != PowerGrid.NONE)
        {
            gather(transformer);
        }
    }

    /**
     * Get the units the next wave waits for.
     * 
     * @return The count.
     */
    private int getWave()
    {
        return Math.min(MOST, WAVE + waves * GROWTH);
    }

    /**
     * Count the units that fight, obey and wait for an order.
     * 
     * @return The count.
     */
    private int count()
    {
        int count = 0;
        for (int i = 0; i < world.getUnitCount(); i++)
        {
            if (isReady(world.getUnit(i)))
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Check if a unit is one of the computer that fights, obeys and has no order.
     * 
     * @param unit The unit.
     * @return <code>true</code> if it is.
     */
    private boolean isReady(Unit unit)
    {
        final boolean fights = unit.getSide() == survey.getSide() && !unit.isLost() && unit.getFight() != null;
        return fights && unit.isControlled() && unit.getFight().getTarget() == Target.NONE;
    }

    /**
     * Send all the units that wait for an order to an enemy.
     * 
     * @param target The enemy.
     */
    private void send(int target)
    {
        for (int i = 0; i < world.getUnitCount(); i++)
        {
            if (isReady(world.getUnit(i)))
            {
                colony.attack(i, target);
            }
        }
    }

    /**
     * Bring the units that wait for an order in front of the Transformer.
     * 
     * @param transformer The Transformer of the enemy.
     */
    private void gather(int transformer)
    {
        final PowerGrid grid = colony.getGrid();
        final int home = survey.getHome();
        final double share = FRONT / Math.sqrt(survey.getSquare(home, transformer));
        final double x = grid.getX(home) + (grid.getX(transformer) - grid.getX(home)) * share;
        final double y = grid.getY(home) + (grid.getY(transformer) - grid.getY(home)) * share;
        for (int i = 0; i < world.getUnitCount(); i++)
        {
            final Unit unit = world.getUnit(i);
            final boolean away = Survey.getSquare(unit.getX(), unit.getY(), x, y) > AROUND * AROUND;
            if (away && !unit.isMoving() && isReady(unit))
            {
                colony.order(i, x, y);
            }
        }
    }

    /**
     * Find a unit of the enemy that is not dormant in the field, the nearest to the home.
     * 
     * @return The rank of the unit, {@link World#NONE} if none.
     */
    private int findIntruder()
    {
        final PowerGrid grid = colony.getGrid();
        int found = World.NONE;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < world.getUnitCount(); i++)
        {
            final Unit unit = world.getUnit(i);
            final boolean awake = unit.getSide() == enemy && !unit.isLost() && !unit.isDormant();
            if (awake && unit.getFight() != null && grid.isInField(unit.getX(), unit.getY()))
            {
                final int home = survey.getHome();
                final double distance = Survey.getSquare(unit.getX(), unit.getY(), grid.getX(home), grid.getY(home));
                if (distance < best)
                {
                    best = distance;
                    found = i;
                }
            }
        }
        return found;
    }

    /**
     * Find the component of the enemy nearest to the home.
     * 
     * @param transformer Its Transformer, which is the one without any other.
     * @return Its footprint.
     */
    private int findNearest(int transformer)
    {
        final Layout layout = world.getLayout();
        int found = transformer;
        for (int i = 0; i < layout.size(); i++)
        {
            final boolean nearer = survey.getSquare(survey.getHome(), i) < survey.getSquare(survey.getHome(), found);
            if (layout.getSide(i) == enemy && nearer)
            {
                found = i;
            }
        }
        return found;
    }
}
