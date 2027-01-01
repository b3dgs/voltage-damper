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
package com.b3dgs.voltagedamper.effect;

/**
 * The surge that tears the picture for a moment when a section trips.
 */
final class Surge
{
    /** How long a surge lasts, in seconds. */
    static final double DURATION = 0.6;

    /** <code>true</code> while something is tripped. */
    private boolean tripped;
    /** The time left, in seconds. */
    private double left;

    /**
     * Create what follows the overloads.
     */
    Surge()
    {
        super();
    }

    /**
     * Advance by one step.
     * 
     * @param now <code>true</code> if something is tripped.
     * @param stepSeconds The duration of the step, in seconds.
     */
    void update(boolean now, double stepSeconds)
    {
        if (now && !tripped)
        {
            left = DURATION;
        }
        else
        {
            left = Math.max(0.0, left - stepSeconds);
        }
        tripped = now;
    }

    /**
     * Get the strength of the surge.
     * 
     * @return The strength, from 1 when it starts to 0 once it is over.
     */
    double getStrength()
    {
        return left / DURATION;
    }
}
