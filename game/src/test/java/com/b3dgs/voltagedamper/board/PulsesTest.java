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
package com.b3dgs.voltagedamper.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.voltagedamper.Game;

/**
 * Test {@link Pulses}.
 */
final class PulsesTest
{
    /** Precision of a place, in cells. */
    private static final double PRECISION = 1.0E-9;
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / Game.RATE;

    /** A board with one trace of power, 7 cells long, then one of signal, 4 cells long. */
    private final Board board = new Board("test",
                                          16,
                                          16,
                                          List.of(),
                                          List.of(new Trace(0.34, new double[] {1.0, 1.0, 8.0, 1.0}),
                                                  new Trace(0.16, new double[] {2.0, 2.0, 2.0, 6.0})),
                                          List.of(),
                                          List.of(),
                                          List.of());

    /**
     * Create the test.
     */
    PulsesTest()
    {
        super();
    }

    /**
     * Test that a pulse runs along its trace from its first point, rests past its end, then runs again.
     */
    @Test
    void testRun()
    {
        final Pulses pulses = new Pulses(board);

        assertEquals(2, pulses.size());
        assertTrue(pulses.isPower(0));
        assertFalse(pulses.isPower(1));
        assertEquals(0.0, pulses.getDistance(0), PRECISION);
        assertTrue(pulses.isRunning(0));
        assertEquals(1.0, pulses.getX(0, 0.0), PRECISION);

        for (int i = 0; i < Game.RATE / 2; i++)
        {
            pulses.update(STEP);
        }
        assertEquals(3.5, pulses.getDistance(0), 1.0E-6);
        assertEquals(4.5, pulses.getX(0, 0.0), 1.0E-6);
        assertEquals(1.0, pulses.getY(0, 0.0), PRECISION);
        assertEquals(3.5, pulses.getX(0, 1.0), 1.0E-6);

        boolean rested = false;
        boolean back = false;
        for (int i = 0; i < 2 * Game.RATE; i++)
        {
            pulses.update(STEP);
            rested |= !pulses.isRunning(0);
            back |= rested && pulses.isRunning(0);
            assertTrue(pulses.getX(0, 0.0) >= 1.0 && pulses.getX(0, 0.0) <= 8.0);
            assertEquals(2.0, pulses.getX(1, 0.0), PRECISION);
            assertTrue(pulses.getY(1, 0.0) >= 2.0 && pulses.getY(1, 0.0) <= 6.0);
        }
        assertTrue(rested);
        assertTrue(back);
    }

    /**
     * Test that the pulses of the board of the game depend on the steps played only.
     */
    @Test
    void testSameEveryRun()
    {
        final Board radio = BoardLoader.load(Game.createResources(), "radio");
        final Pulses first = new Pulses(radio);
        final Pulses second = new Pulses(radio);
        for (int i = 0; i < 10 * Game.RATE; i++)
        {
            first.update(STEP);
            second.update(STEP);
        }

        for (int i = 0; i < first.size(); i++)
        {
            assertEquals(Double.doubleToLongBits(first.getDistance(i)), Double.doubleToLongBits(second.getDistance(i)));
            assertEquals(first.isRunning(i), second.isRunning(i));
        }
    }
}
