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

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Test {@link Surge}.
 */
final class SurgeTest
{
    /** Precision. */
    private static final double PRECISION = 1.0E-9;

    /**
     * Create the test.
     */
    SurgeTest()
    {
        super();
    }

    /**
     * Test that a surge starts when something trips, fades while it stays tripped, and comes back at the next one only.
     */
    @Test
    void testSurge()
    {
        final Surge surge = new Surge();
        surge.update(false, 0.1);

        assertEquals(0.0, surge.getStrength(), PRECISION);

        surge.update(true, 0.1);

        assertEquals(1.0, surge.getStrength(), PRECISION);

        surge.update(true, Surge.DURATION / 2.0);

        assertEquals(0.5, surge.getStrength(), PRECISION);

        surge.update(true, Surge.DURATION);
        surge.update(true, Surge.DURATION);

        assertEquals(0.0, surge.getStrength(), PRECISION);

        surge.update(false, 0.1);
        surge.update(true, 0.1);

        assertEquals(1.0, surge.getStrength(), PRECISION);
    }
}
