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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

/**
 * Test {@link CpuBloom}.
 */
final class CpuBloomTest
{
    /** Width of the frame, not a whole number of squares. */
    private static final int WIDTH = 101;
    /** Height of the frame, not a whole number of squares. */
    private static final int HEIGHT = 75;
    /** A color too dark to glow. */
    private static final int DARK = 0xFF204060;
    /** White. */
    private static final int WHITE = 0xFFFFFFFF;

    /** The filter. */
    private final CpuBloom bloom = new CpuBloom();

    /**
     * Create the test.
     */
    CpuBloomTest()
    {
        super();
    }

    /**
     * Run the filter on a frame.
     * 
     * @param source The frame.
     * @param width Its width.
     * @param height Its height.
     * @return The result.
     */
    private int[] apply(int[] source, int width, int height)
    {
        final int[] target = new int[source.length];
        bloom.apply(source, width, height, target, width, height);
        return target;
    }

    /**
     * Create a dark frame.
     * 
     * @return The frame.
     */
    private static int[] createDark()
    {
        final int[] frame = new int[WIDTH * HEIGHT];
        Arrays.fill(frame, DARK);
        return frame;
    }

    /**
     * Test that a frame where nothing is bright is unchanged but for its corners, which are darker.
     */
    @Test
    void testDark()
    {
        final int[] result = apply(createDark(), WIDTH, HEIGHT);

        assertEquals(DARK, result[HEIGHT / 2 * WIDTH + WIDTH / 2]);
        assertTrue((result[0] & 0xFF) < (DARK & 0xFF));

        bloom.setParameter(Bloom.CORNERS.name(), 0.0F);

        assertEquals(DARK, apply(createDark(), WIDTH, HEIGHT)[0]);
    }

    /**
     * Test that something bright spreads its light around, less and less, up to a distance, and that the parameters
     * set from where it glows and how much. A frame of another size works too.
     */
    @Test
    void testGlow()
    {
        bloom.setParameter(Bloom.CORNERS.name(), 0.0F);
        final int[] frame = createDark();
        for (int i = 0; i < 64; i++)
        {
            frame[(32 + i / 8) * WIDTH + 48 + i % 8] = WHITE;
        }
        final int row = 36 * WIDTH;
        final int[] result = apply(frame, WIDTH, HEIGHT);

        assertEquals(WHITE, result[row + 52]);
        assertTrue((result[row + 58] & 0xFF) > (result[row + 66] & 0xFF));
        assertTrue((result[row + 66] & 0xFF) > (DARK & 0xFF));
        assertEquals(DARK, result[row + 90]);

        bloom.setParameter(Bloom.GLOW.name(), 0.0F);

        assertEquals(DARK, apply(frame, WIDTH, HEIGHT)[row + 58]);

        bloom.setParameter(Bloom.GLOW.name(), 1.0F);
        bloom.setParameter(Bloom.THRESHOLD.name(), 1.0F);

        assertEquals(DARK, apply(frame, WIDTH, HEIGHT)[row + 58]);

        final int[] small = new int[8 * 8];
        Arrays.fill(small, DARK);

        assertEquals(DARK, apply(small, 8, 8)[0]);
    }

    /**
     * Test that a surge moves the colors of a picture aside, each one its way, and that an unknown parameter does
     * nothing.
     */
    @Test
    void testSurge()
    {
        bloom.setParameter(Bloom.CORNERS.name(), 0.0F);
        bloom.setParameter(Bloom.GLOW.name(), 0.0F);
        final int width = 800;
        final int[] frame = new int[width * 2];
        Arrays.fill(frame, 0xFF000000);
        frame[400] = WHITE;
        bloom.setParameter("unknown", 1.0F);

        assertEquals(WHITE, apply(frame, width, 2)[400]);

        bloom.setParameter(Bloom.SURGE.name(), 1.0F);
        final int[] result = apply(frame, width, 2);

        assertNotEquals(WHITE, result[400]);
        assertEquals(1, Arrays.stream(result).filter(color -> color == 0xFFFF0000).count());
        assertEquals(1, Arrays.stream(result).filter(color -> color == 0xFF00FF00).count());
        assertEquals(1, Arrays.stream(result).filter(color -> color == 0xFF0000FF).count());
    }
}
