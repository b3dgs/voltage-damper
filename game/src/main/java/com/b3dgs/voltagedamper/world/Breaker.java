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

import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.ComponentKind;

/**
 * What an overload does to the grid of a player. The section that trips stays in the dark for a time, its components
 * damaged. Then one reset arms it again, and the components the power reaches start one after the other, in the order
 * they were built, each with a peak of current.
 */
public final class Breaker
{
    /** The time a section stays in the dark before it can be armed again, in seconds. */
    public static final double DARK_TIME = 8.0;
    /** The time between the starts of two components, which is the one of the peak of each, in seconds. */
    public static final double STAGE_TIME = 0.5;
    /** What a component draws when it starts, in times its current. */
    public static final int PEAK = 2;
    /** The share of the supply from which the load is near an overload. */
    public static final double WARNING = 0.9;
    /** What a component loses at each overload, and the least it keeps: one part of its life in this. */
    public static final int DAMAGE = 10;

    /** The grid of power. */
    private final PowerGrid grid;
    /** What is left of the dark of each footprint, in seconds. */
    private final double[] darks;
    /** What can be armed now, to give it to the grid. */
    private final boolean[] ready;
    /** The damage of the component of each footprint. */
    private final int[] damages;
    /** The rank of each component in the order they were built, 0 for those of the start. */
    private final int[] ranks;
    /** The number of components built. */
    private int built;
    /** The component that draws its peak, {@link PowerGrid#NONE} for none. */
    private int starting = PowerGrid.NONE;
    /** What is left of this peak, in seconds. */
    private double stage;

    /**
     * Create the breaker, nothing tripped.
     * 
     * @param grid The grid of power.
     */
    Breaker(PowerGrid grid)
    {
        super();
        this.grid = grid;
        darks = new double[grid.size()];
        ready = new boolean[grid.size()];
        damages = new int[grid.size()];
        ranks = new int[grid.size()];
    }

    /**
     * Note a component that was just built: it is whole, and starts after the others.
     * 
     * @param footprint Its footprint.
     */
    void add(int footprint)
    {
        built++;
        ranks[footprint] = built;
        damages[footprint] = 0;
    }

    /**
     * Trip a section: it goes dark, and its components of the player are damaged, never to their end.
     * 
     * @param section The section.
     */
    void trip(int section)
    {
        for (int i = 0; i < darks.length; i++)
        {
            if (grid.getSection(i) == section)
            {
                darks[i] = DARK_TIME;
                final ComponentKind kind = grid.getKind(i);
                if (kind != null)
                {
                    wear(i, kind, kind.getLife() / DAMAGE);
                }
            }
        }
        grid.trip(section);
    }

    /**
     * Damage a component of the player in a fight.
     * 
     * @param footprint Its footprint.
     * @param damage The damage.
     */
    void hurt(int footprint, int damage)
    {
        damages[footprint] += damage;
    }

    /**
     * Wear a component of the player, never to its end.
     * 
     * @param footprint Its footprint.
     * @param kind What it is.
     * @param damage The damage.
     */
    void wear(int footprint, ComponentKind kind, int damage)
    {
        final int life = kind.getLife();
        final int most = Math.max(damages[footprint], life - life / DAMAGE);
        damages[footprint] = Math.min(most, damages[footprint] + damage);
    }

    /**
     * Forget a component that is no longer there: a part of the dark goes with it.
     * 
     * @param footprint Its footprint.
     */
    void forget(int footprint)
    {
        damages[footprint] = 0;
        darks[footprint] = 0.0;
        if (starting == footprint)
        {
            starting = PowerGrid.NONE;
        }
    }

    /**
     * Arm again all that was in the dark for long enough.
     * 
     * @return <code>true</code> if there was something to arm.
     */
    boolean reset()
    {
        final boolean armed = isReady();
        if (armed)
        {
            for (int i = 0; i < ready.length; i++)
            {
                ready[i] = grid.isTripped(i) && darks[i] <= 0.0;
            }
            grid.arm(ready);
        }
        return armed;
    }

    /**
     * Advance by one fixed step: the dark goes on, and the next component starts once the peak of the last one is over.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    void update(double stepSeconds)
    {
        for (int i = 0; i < darks.length; i++)
        {
            darks[i] = Math.max(0.0, darks[i] - stepSeconds);
        }
        stage = Math.max(0.0, stage - stepSeconds);
        if (stage <= 0.0)
        {
            starting = findNext();
            if (starting != PowerGrid.NONE)
            {
                grid.start(starting);
                stage = STAGE_TIME;
            }
        }
    }

    /**
     * Check if a component draws the peak of its start.
     * 
     * @param footprint Its footprint.
     * @return <code>true</code> if it does.
     */
    public boolean isStarting(int footprint)
    {
        return footprint == starting;
    }

    /**
     * Check if something tripped and is not armed again yet.
     * 
     * @return <code>true</code> if something did.
     */
    public boolean isTripped()
    {
        boolean tripped = false;
        for (int i = 0; i < darks.length && !tripped; i++)
        {
            tripped = grid.isTripped(i);
        }
        return tripped;
    }

    /**
     * Check if a reset would arm something.
     * 
     * @return <code>true</code> if it would.
     */
    public boolean isReady()
    {
        return isTripped() && getDark() <= 0.0;
    }

    /**
     * Get the time before a reset can arm something.
     * 
     * @return The shortest time left in the dark, in seconds, 0 if nothing tripped.
     */
    public double getDark()
    {
        double least = DARK_TIME;
        for (int i = 0; i < darks.length; i++)
        {
            if (grid.isTripped(i))
            {
                least = Math.min(least, darks[i]);
            }
        }
        return isTripped() ? least : 0.0;
    }

    /**
     * Get what is left of the life of a component of the player.
     * 
     * @param footprint Its footprint.
     * @return The share, from 0 to 1, 1 if the player has none there.
     */
    public double getLife(int footprint)
    {
        final ComponentKind kind = grid.getKind(footprint);
        return kind == null ? 1.0 : 1.0 - damages[footprint] / (double) kind.getLife();
    }

    /**
     * Find the next component to start: the first built of those that wait.
     * 
     * @return Its footprint, {@link PowerGrid#NONE} if none waits.
     */
    private int findNext()
    {
        int next = PowerGrid.NONE;
        for (int i = 0; i < ranks.length; i++)
        {
            if (grid.isWaiting(i) && (next == PowerGrid.NONE || ranks[i] < ranks[next]))
            {
                next = i;
            }
        }
        return next;
    }
}
