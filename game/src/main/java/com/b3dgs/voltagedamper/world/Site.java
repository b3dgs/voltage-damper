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

import com.b3dgs.voltagedamper.roster.ComponentKind;

/**
 * A component being soldered on a footprint, paid for already.
 */
public final class Site
{
    /** The component. */
    private final ComponentKind kind;
    /** The work done, in seconds. */
    private double done;

    /**
     * Create the site, no work done yet.
     * 
     * @param kind The component.
     */
    Site(ComponentKind kind)
    {
        super();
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
