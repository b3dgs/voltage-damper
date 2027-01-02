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
package com.b3dgs.voltagedamper.climate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.voltagedamper.board.Ambience;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.FootprintSize;
import com.b3dgs.voltagedamper.board.Zone;

/**
 * Test {@link Climate}.
 */
final class ClimateTest
{
    /** Precision of a value. */
    private static final double PRECISION = 1.0E-9;
    /** Beats in a minute. */
    private static final int MINUTE = (int) (60.0 / Climate.BEAT);

    /** A footprint of four cells. */
    private final Footprint place = new Footprint("A", 10, 10, FootprintSize.MEDIUM, false);
    /** A climate with a humid zone around the footprint and a window in a corner. */
    private final Climate climate = new Climate(new Board("test",
                                                          30,
                                                          20,
                                                          List.of(place),
                                                          List.of(),
                                                          List.of(),
                                                          List.of(),
                                                          List.of(),
                                                          new Ambience(List.of(new Zone(11.0, 11.0, 4.0)),
                                                                       List.of(new Zone(25.0, 4.0, 2.0)))));

    /**
     * Create the test.
     */
    ClimateTest()
    {
        super();
    }

    /**
     * Let the climate change.
     * 
     * @param beats The count of its beats.
     */
    private void play(int beats)
    {
        for (int i = 0; i < beats; i++)
        {
            climate.update();
        }
    }

    /**
     * Test that the heat spreads around what gives it, falls with the distance, then leaves the board.
     */
    @Test
    void testHeat()
    {
        assertEquals(Climate.AMBIENT, climate.getTemperature(place), PRECISION);

        for (int i = 0; i < MINUTE; i++)
        {
            climate.warm(place, 0, 100.0);
            climate.update();
        }
        final double hot = climate.getTemperature(11.0, 11.0);

        assertTrue(climate.isHot(11.0, 11.0));
        assertTrue(hot > climate.getTemperature(14.0, 11.0));
        assertTrue(climate.getTemperature(14.0, 11.0) > climate.getTemperature(18.0, 11.0));
        assertTrue(climate.getTemperature(18.0, 11.0) > Climate.AMBIENT);
        // The same on both sides, so that no player has an advantage.
        assertEquals(climate.getTemperature(7.5, 10.5), climate.getTemperature(14.5, 10.5), 1.0);

        play(2 * MINUTE);

        assertFalse(climate.isHot(11.0, 11.0));
        assertEquals(Climate.AMBIENT, climate.getTemperature(place), 2.0);
    }

    /**
     * Test the heat of one place, and the share taken around a footprint.
     */
    @Test
    void testCool()
    {
        climate.warm(3.5, 3.5, 40.0);

        assertEquals(Climate.AMBIENT + 40.0, climate.getTemperature(3.2, 3.9), PRECISION);
        assertEquals(Climate.AMBIENT, climate.cool(place, 2, 0.5), PRECISION);

        climate.warm(place, 1, 16.0 * 20.0);

        assertEquals(Climate.AMBIENT + 20.0, climate.cool(place, 2, 0.5), PRECISION);
        assertEquals(Climate.AMBIENT + 10.0, climate.getTemperature(place), PRECISION);
        assertEquals(Climate.AMBIENT + 40.0, climate.getTemperature(3.5, 3.5), PRECISION);

        // Out of the board: the nearest cell.
        climate.warm(-5.0, 50.0, 7.0);

        assertEquals(Climate.AMBIENT + 7.0, climate.getTemperature(0.0, 19.9), PRECISION);
    }

    /**
     * Test that the heat dries a humid place, and that the water comes back once it is cold.
     */
    @Test
    void testWater()
    {
        assertTrue(climate.isHumid(place));
        assertEquals(1.0, climate.getWater(11.0, 11.0), PRECISION);
        assertEquals(0.0, climate.getWater(20.0, 11.0), PRECISION);

        for (int i = 0; i < MINUTE; i++)
        {
            climate.warm(place, 0, 100.0);
            climate.update();
        }

        assertFalse(climate.isHumid(place));
        assertEquals(0.0, climate.getWater(11.0, 11.0), PRECISION);

        play(3 * MINUTE);

        assertTrue(climate.isHumid(place));
        assertEquals(1.0, climate.getWater(11.0, 11.0), PRECISION);
        assertEquals(0.0, climate.getWater(20.0, 11.0), PRECISION);
    }

    /**
     * Test the lit places: a window always, around a lamp while it is on.
     */
    @Test
    void testLight()
    {
        assertEquals(1, climate.getWindows().size());
        assertTrue(climate.isLit(25.0, 5.9));
        assertFalse(climate.isLit(25.0, 6.1));
        assertFalse(climate.isLit(11.0, 11.0));

        climate.light(0, true);

        assertTrue(climate.isLamp(0));
        assertTrue(climate.isLit(11.0 + Climate.LAMP, 11.0));
        assertFalse(climate.isLit(11.1 + Climate.LAMP, 11.0));

        climate.light(0, false);

        assertFalse(climate.isLit(11.0, 11.0));
    }
}
