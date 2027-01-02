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

import com.b3dgs.voltagedamper.roster.Buildable;

/**
 * The units a Microprocessor makes, one after the other, paid for already.
 */
public final class Workshop
{
    /** The most units that wait, the one being made included. */
    public static final int CAPACITY = 5;

    /** The units to make or the upgrades to research, the first one being made. */
    private final Buildable[] queue = new Buildable[CAPACITY];
    /** The number of units to make. */
    private int count;
    /** The work done on the first one, in seconds. */
    private double done;

    /**
     * Create the workshop, with nothing to make.
     */
    Workshop()
    {
        super();
    }

    /**
     * Add a unit to make, or an upgrade to research.
     * 
     * @param kind The unit or the upgrade.
     */
    void add(Buildable kind)
    {
        queue[count] = kind;
        count++;
    }

    /**
     * Work on the first unit.
     * 
     * @param seconds The time of work.
     * @return <code>true</code> once it is made and waits to leave.
     */
    boolean work(double seconds)
    {
        done = Math.min(queue[0].getTime(), done + seconds);
        return done >= queue[0].getTime();
    }

    /**
     * Take the first unit, made, and start the next one.
     */
    void next()
    {
        System.arraycopy(queue, 1, queue, 0, CAPACITY - 1);
        count--;
        done = 0.0;
    }

    /**
     * Forget all the units to make.
     * 
     * @return The copper that was paid for them.
     */
    int clear()
    {
        int paid = 0;
        for (int i = 0; i < count; i++)
        {
            paid += queue[i].getCost();
        }
        count = 0;
        done = 0.0;
        return paid;
    }

    /**
     * Check if something is to be made.
     * 
     * @param kind The unit or the upgrade.
     * @return <code>true</code> if it is made or waits.
     */
    boolean contains(Buildable kind)
    {
        boolean found = false;
        for (int i = 0; i < count && !found; i++)
        {
            found = queue[i] == kind;
        }
        return found;
    }

    /**
     * Get the number of units to make.
     * 
     * @return The count, the one being made included.
     */
    public int getCount()
    {
        return count;
    }

    /**
     * Get the unit or the upgrade being made.
     * 
     * @return What is made, <code>null</code> if none.
     */
    public Buildable getCurrent()
    {
        return count > 0 ? queue[0] : null;
    }

    /**
     * Get the share of the work done on the unit being made.
     * 
     * @return The share, from 0 to 1, 0 if none.
     */
    public double getProgress()
    {
        return count > 0 ? done / queue[0].getTime() : 0.0;
    }
}
