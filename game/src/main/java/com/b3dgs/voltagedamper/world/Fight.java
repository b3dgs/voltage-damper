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

/**
 * What a unit that fights is at: the enemy it goes for, by an order or by itself, the place it guards, and the time
 * before it can arc again.
 */
public final class Fight
{
    /** Time between two looks at what is around, in seconds. */
    static final double WATCH = 0.25;

    /** The enemy the unit goes for. */
    private int target = Target.NONE;
    /** <code>true</code> if the player ordered it. */
    private boolean ordered;
    /** <code>true</code> while the unit left the place it guards by itself. */
    private boolean chasing;
    /** The place it guards, horizontally, in cells. */
    private double holdX;
    /** The place it guards, vertically, in cells. */
    private double holdY;
    /** The time before the next arc, in seconds. */
    private double cooldown;
    /** The time before the next look around, in seconds. */
    private double delay;

    /**
     * Create the fight, with no enemy.
     */
    Fight()
    {
        super();
    }

    /**
     * Advance by one fixed step.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     * @return <code>true</code> if it is the time to look around.
     */
    boolean update(double stepSeconds)
    {
        cooldown = Math.max(0.0, cooldown - stepSeconds);
        delay -= stepSeconds;
        final boolean looks = delay <= 0.0;
        if (looks)
        {
            delay += WATCH;
        }
        return looks;
    }

    /**
     * Go for an enemy by order of the player.
     * 
     * @param enemy The enemy.
     */
    void order(int enemy)
    {
        target = enemy;
        ordered = true;
        chasing = false;
        delay = 0.0;
    }

    /**
     * Go for an enemy near the place to guard, which is the one the unit is at if it did not leave it yet.
     * 
     * @param enemy The enemy.
     * @param x The place of the unit, horizontally, in cells.
     * @param y The place of the unit, vertically, in cells.
     */
    void chase(int enemy, double x, double y)
    {
        if (!chasing)
        {
            chasing = true;
            holdX = x;
            holdY = y;
        }
        target = enemy;
        ordered = false;
    }

    /**
     * Forget the enemy, and guard the next place the unit stops at.
     */
    void stop()
    {
        target = Target.NONE;
        ordered = false;
        chasing = false;
    }

    /**
     * Forget the enemy, and still guard the same place.
     */
    void forget()
    {
        target = Target.NONE;
        ordered = false;
    }

    /**
     * Note an arc.
     * 
     * @param period The time before the next one, in seconds.
     */
    void arc(double period)
    {
        cooldown = period;
    }

    /**
     * Check if the unit can arc.
     * 
     * @return <code>true</code> if it can.
     */
    boolean isReady()
    {
        return cooldown <= 0.0;
    }

    /**
     * Check if the unit left by itself the place it guards.
     * 
     * @return <code>true</code> if it did.
     */
    boolean isChasing()
    {
        return chasing;
    }

    /**
     * Get the place the unit guards, horizontally.
     * 
     * @return The place in cells.
     */
    double getHoldX()
    {
        return holdX;
    }

    /**
     * Get the place the unit guards, vertically.
     * 
     * @return The place in cells.
     */
    double getHoldY()
    {
        return holdY;
    }

    /**
     * Get the enemy the unit goes for.
     * 
     * @return The target, {@link Target#NONE} if none.
     */
    public int getTarget()
    {
        return target;
    }

    /**
     * Check if the unit goes for its enemy by order of the player.
     * 
     * @return <code>true</code> if it does.
     */
    public boolean isOrdered()
    {
        return ordered;
    }
}
