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
import com.b3dgs.voltagedamper.roster.Boost;
import com.b3dgs.voltagedamper.roster.ComponentKind;

/**
 * The overclocks of a player: a component that makes something works faster for a few seconds and draws as many times
 * more, then cools before the next time. A crystal around it makes it faster still.
 */
public final class Overclock
{
    /** How many times faster a component works. */
    public static final int FASTER = 2;
    /** How many times faster it works near a powered crystal. */
    public static final int FASTEST = 3;
    /** The time before it can be asked again, once it is over, in seconds. */
    public static final double WAIT_TIME = 10.0;

    /** The grid of power. */
    private final PowerGrid grid;
    /** What is left of the overclock of each footprint, and of the wait after it, in seconds. */
    private final double[] lefts;

    /**
     * Create the overclocks, none running.
     * 
     * @param grid The grid of power.
     */
    Overclock(PowerGrid grid)
    {
        super();
        this.grid = grid;
        lefts = new double[grid.size()];
    }

    /**
     * Start an overclock.
     * 
     * @param footprint The footprint of the component.
     */
    void start(int footprint)
    {
        lefts[footprint] = Boost.OVERCLOCK.getTime() + WAIT_TIME;
    }

    /**
     * Forget the overclock of a component that is no longer there.
     * 
     * @param footprint Its footprint.
     */
    void forget(int footprint)
    {
        lefts[footprint] = 0.0;
    }

    /**
     * Update the times.
     * 
     * @param stepSeconds The duration of the step in seconds.
     */
    void update(double stepSeconds)
    {
        for (int i = 0; i < lefts.length; i++)
        {
            lefts[i] = Math.max(0.0, lefts[i] - stepSeconds);
        }
    }

    /**
     * Check if a component can be overclocked, for its time since the last one.
     * 
     * @param footprint Its footprint.
     * @return <code>true</code> if it can.
     */
    public boolean isReady(int footprint)
    {
        return lefts[footprint] <= 0.0;
    }

    /**
     * Check if a component is overclocked.
     * 
     * @param footprint Its footprint.
     * @return <code>true</code> if it is.
     */
    public boolean isRunning(int footprint)
    {
        return lefts[footprint] > WAIT_TIME;
    }

    /**
     * Get how many times faster a component works, and draws more.
     * 
     * @param footprint Its footprint.
     * @return The factor, 1 without overclock.
     */
    int getFactor(int footprint)
    {
        int factor = 1;
        if (isRunning(footprint))
        {
            final boolean near = grid.isNear(grid.getX(footprint), grid.getY(footprint), ComponentKind.CRYSTAL);
            factor = near ? FASTEST : FASTER;
        }
        return factor;
    }
}
