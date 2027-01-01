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

import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.roster.ComponentKind;

/**
 * A component being soldered on a footprint, paid for already.
 */
public final class Site
{
    /** The player who pays for it. */
    private final Side side;
    /** The component. */
    private final ComponentKind kind;
    /** The work done, in seconds. */
    private double done;
    /** <code>true</code> once the enemy undid all the work. */
    private boolean undone;

    /**
     * Create the site, no work done yet.
     * 
     * @param side The player who pays for it.
     * @param kind The component.
     */
    Site(Side side, ComponentKind kind)
    {
        super();
        this.side = side;
        this.kind = kind;
    }

    /**
     * Work on it.
     * 
     * @param seconds The time of work.
     * @return <code>true</code> once the component is soldered.
     */
    boolean work(double seconds)
    {
        done += seconds;
        return done >= kind.getTime();
    }

    /**
     * Undo some of the work: the damage that would take a share of the life of the component takes this share of the
     * work.
     * 
     * @param damage The damage.
     */
    void hurt(int damage)
    {
        done = Math.max(0.0, done - damage * kind.getTime() / kind.getLife());
        undone = done <= 0.0;
    }

    /**
     * Check if all the work was undone by the enemy.
     * 
     * @return <code>true</code> if it was.
     */
    boolean isUndone()
    {
        return undone;
    }

    /**
     * Get the player who pays for it.
     * 
     * @return The player.
     */
    public Side getSide()
    {
        return side;
    }

    /**
     * Get the component.
     * 
     * @return The component.
     */
    public ComponentKind getKind()
    {
        return kind;
    }

    /**
     * Get the share of the work done.
     * 
     * @return The share, from 0 to 1.
     */
    public double getProgress()
    {
        return Math.min(1.0, done / kind.getTime());
    }
}
