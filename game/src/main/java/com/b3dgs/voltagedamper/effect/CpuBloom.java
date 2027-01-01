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

import com.b3dgs.lionengine.render.CpuFilter;

/**
 * {@link Bloom} without a GPU: what is bright is gathered in squares of {@value #SQUARE} pixels, spread over the
 * squares around, and added back to the frame, smoothly between two squares. It allocates only when the size of the
 * frame changes.
 */
final class CpuBloom implements CpuFilter
{
    /** Side of a square, in pixels. */
    private static final int SQUARE = 8;
    /** Shift that divides by this side. */
    private static final int SQUARE_SHIFT = 3;
    /** Distance between two pixels read in a square. */
    private static final int STRIDE = 2;
    /** Number of channels. */
    private static final int CHANNELS = 3;
    /** Largest value of a channel. */
    private static final int CHANNEL = 0xFF;
    /** Makes a color opaque. */
    private static final int OPAQUE = 0xFF000000;
    /** Shift of the red. */
    private static final int RED = 16;
    /** Shift of the green. */
    private static final int GREEN = 8;
    /** One, for the numbers counted in parts of it. */
    private static final int ONE = 256;
    /** Shift that divides by one. */
    private static final int ONE_SHIFT = 8;
    /** What a square keeps of its light, in parts of one. */
    private static final int SPREAD = 70;
    /** What a square gives to the one next to it, in parts of one. */
    private static final int SPREAD_NEAR = 62;
    /** What a square gives to the one after, in parts of one. */
    private static final int SPREAD_FAR = 31;
    /** Number of pixels read in a square. */
    private static final int READ = SQUARE / STRIDE * (SQUARE / STRIDE);
    /** How far the picture tears at the strongest surge, as a share of its width. */
    private static final double TEAR = 0.004;
    /** How far the colors split at the strongest surge, as a share of the width. */
    private static final double SPLIT = 0.005;
    /** Number of waves of a picture that tears, in radians over its height. */
    private static final double WAVES = 90.0;
    /** Turn of these waves over a surge, in radians. */
    private static final double TURN = 25.0;

    /** From where a channel is bright, from 0 to 255. */
    private int threshold = toLevel(Bloom.THRESHOLD.defaultValue(), CHANNEL);
    /** The strength of the glow, in parts of one. */
    private int glow = toLevel(Bloom.GLOW.defaultValue(), ONE);
    /** How much darker the corners are, in parts of one. */
    private int corners = toLevel(Bloom.CORNERS.defaultValue(), ONE);
    /** The strength of the surge. */
    private double surge = Bloom.SURGE.defaultValue();
    /** The number of squares in a row, one more than the frame needs. */
    private int columns;
    /** The number of rows of squares, one more than the frame needs. */
    private int rows;
    /** The red gathered in the current square. */
    private int reds;
    /** The green gathered in the current square. */
    private int greens;
    /** The blue gathered in the current square. */
    private int blue;
    /** The light of the squares, channel after channel. */
    private int[] light = {};
    /** The light of the squares while it spreads. */
    private int[] halo = {};
    /** The light of the squares along the current row of pixels. */
    private int[] line = {};
    /** How far each column is from the middle of the frame. */
    private int[] fade = {};

    /**
     * Create the filter.
     */
    CpuBloom()
    {
        super();
    }

    /**
     * Count a share.
     * 
     * @param value The share.
     * @param one What one is.
     * @return The count.
     */
    private static int toLevel(double value, int one)
    {
        return (int) Math.round(value * one);
    }

    @Override
    public void setParameter(String name, float value)
    {
        if (Bloom.THRESHOLD.name().equals(name))
        {
            threshold = toLevel(value, CHANNEL);
        }
        else if (Bloom.GLOW.name().equals(name))
        {
            glow = toLevel(value, ONE);
        }
        else if (Bloom.CORNERS.name().equals(name))
        {
            corners = toLevel(value, ONE);
        }
        else if (Bloom.SURGE.name().equals(name))
        {
            surge = value;
        }
    }

    @Override
    public void apply(int[] source, int sourceWidth, int sourceHeight, int[] target, int targetWidth, int targetHeight)
    {
        resize(targetWidth, targetHeight);
        gather(source, targetWidth, targetHeight);
        spread(light, halo, CHANNELS, columns, rows, columns * CHANNELS);
        spread(halo, light, columns * CHANNELS, rows, columns, CHANNELS);
        for (int y = 0; y < targetHeight; y++)
        {
            readLine(y);
            if (surge > 0.0)
            {
                tear(source, target, targetWidth, targetHeight, y);
            }
            else
            {
                System.arraycopy(source, y * targetWidth, target, y * targetWidth, targetWidth);
            }
            compose(target, targetWidth, targetHeight, y);
        }
    }

    /**
     * Make the squares of a frame.
     * 
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     */
    private void resize(int width, int height)
    {
        final int wide = (width + SQUARE - 1) / SQUARE + 1;
        final int high = (height + SQUARE - 1) / SQUARE + 1;
        if (wide != columns || high != rows)
        {
            columns = wide;
            rows = high;
            light = new int[wide * high * CHANNELS];
            halo = new int[light.length];
            line = new int[wide * CHANNELS];
        }
        if (fade.length != width)
        {
            fade = new int[width];
            for (int x = 0; x < width; x++)
            {
                fade[x] = away(x, width);
            }
        }
    }

    /**
     * Gather what is bright in the squares.
     * 
     * @param source The frame.
     * @param width Its width, in pixels.
     * @param height Its height, in pixels.
     */
    private void gather(int[] source, int width, int height)
    {
        for (int square = 0; square < columns * rows; square++)
        {
            final int left = square % columns * SQUARE;
            final int top = square / columns * SQUARE;
            reds = 0;
            greens = 0;
            blue = 0;
            for (int y = top; y < Math.min(top + SQUARE, height); y += STRIDE)
            {
                gatherLine(source, y * width + left, y * width + Math.min(left + SQUARE, width));
            }
            light[square * CHANNELS] = reds / READ;
            light[square * CHANNELS + 1] = greens / READ;
            light[square * CHANNELS + 2] = blue / READ;
        }
    }

    /**
     * Gather what is bright in a line of a square.
     * 
     * @param source The frame.
     * @param first The first pixel of the line.
     * @param end The pixel after the last one.
     */
    private void gatherLine(int[] source, int first, int end)
    {
        for (int i = first; i < end; i += STRIDE)
        {
            final int color = source[i];
            final int most = Math.max(color >> RED & CHANNEL, Math.max(color >> GREEN & CHANNEL, color & CHANNEL));
            if (most > threshold)
            {
                final int share = (most - threshold) * ONE / most;
                reds += (color >> RED & CHANNEL) * share;
                greens += (color >> GREEN & CHANNEL) * share;
                blue += (color & CHANNEL) * share;
            }
        }
    }

    /**
     * Spread the light of the squares in one direction.
     * 
     * @param from The light.
     * @param to Where the spread light goes.
     * @param step The distance between two squares in this direction.
     * @param count The number of squares in this direction.
     * @param lines The number of lines of squares.
     * @param next The distance between two lines.
     */
    private static void spread(int[] from, int[] to, int step, int count, int lines, int next)
    {
        for (int square = 0; square < lines * count; square++)
        {
            final int rank = square % count;
            final int place = square / count * next + rank * step;
            final int near = Math.min(rank, 1) * step;
            final int far = Math.min(rank, 2) * step;
            final int nearAfter = Math.min(count - 1 - rank, 1) * step;
            final int farAfter = Math.min(count - 1 - rank, 2) * step;
            for (int i = place; i < place + CHANNELS; i++)
            {
                to[i] = (from[i] * SPREAD
                         + (from[i - near] + from[i + nearAfter]) * SPREAD_NEAR
                         + (from[i - far] + from[i + farAfter]) * SPREAD_FAR)
                        / ONE;
            }
        }
    }

    /**
     * Read the light of the squares along a row of pixels, with the strength of the glow.
     * 
     * @param y The row.
     */
    private void readLine(int y)
    {
        final int middle = Math.max(0, y - SQUARE / 2);
        final int top = middle / SQUARE * columns * CHANNELS;
        final int below = middle % SQUARE;
        for (int i = 0; i < line.length; i++)
        {
            final int high = light[top + i];
            line[i] = (high * SQUARE + (light[top + line.length + i] - high) * below) / SQUARE * glow / ONE;
        }
    }

    /**
     * Copy a row of pixels as a surge tears it: moved aside, its red and its blue split from its green.
     * 
     * @param source The frame.
     * @param target Where the row goes.
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     * @param y The row.
     */
    private void tear(int[] source, int[] target, int width, int height, int y)
    {
        final double wave = Math.sin(WAVES * y / height + surge * TURN);
        final int aside = (int) Math.round(wave * surge * TEAR * width);
        final int split = (int) Math.round(surge * SPLIT * width);
        final int row = y * width;
        final int last = width - 1;
        for (int x = 0; x < width; x++)
        {
            final int place = x + aside;
            final int first = source[row + limit(place + split, last)] & CHANNEL << RED;
            final int second = source[row + limit(place, last)] & CHANNEL << GREEN;
            final int third = source[row + limit(place - split, last)] & CHANNEL;
            target[row + x] = OPAQUE | first | second | third;
        }
    }

    /**
     * Keep the place of a pixel in its row. Written here: <code>Math.clamp</code> is missing on a part of the
     * platforms.
     * 
     * @param place The place.
     * @param last The last one of the row.
     * @return The nearest place in the row.
     */
    private static int limit(int place, int last)
    {
        int kept = place;
        if (place < 0)
        {
            kept = 0;
        }
        else if (place > last)
        {
            kept = last;
        }
        return kept;
    }

    /**
     * Add the glow to a row of pixels, and darken it toward the corners.
     * 
     * @param target The frame.
     * @param width Its width, in pixels.
     * @param height Its height, in pixels.
     * @param y The row.
     */
    private void compose(int[] target, int width, int height, int y)
    {
        final int row = y * width;
        final int faded = away(y, height);
        for (int x = 0; x < width; x++)
        {
            final int middle = Math.max(0, x - SQUARE / 2);
            final int left = (middle >> SQUARE_SHIFT) * CHANNELS;
            final int after = middle & SQUARE - 1;
            final int color = target[row + x];
            final int kept = ONE - (corners * (faded + fade[x]) >> ONE_SHIFT);
            final int low = add(color >> GREEN & CHANNEL, left + 1, after, kept) << GREEN
                            | add(color & CHANNEL, left + 2, after, kept);
            target[row + x] = OPAQUE | add(color >> RED & CHANNEL, left, after, kept) << RED | low;
        }
    }

    /**
     * Get how far a row or a column is from the middle of the frame.
     * 
     * @param place The row or the column.
     * @param size The number of them.
     * @return The square of the distance, as a share of the size, in parts of one.
     */
    private static int away(int place, int size)
    {
        final double share = (double) place / size - 1.0 / 2.0;
        return (int) (share * share * ONE);
    }

    /**
     * Add the glow to a channel.
     * 
     * @param value The channel.
     * @param left The square on the left, in the current row.
     * @param after The distance from it, in pixels.
     * @param kept What the channel keeps, in parts of one.
     * @return The channel.
     */
    private int add(int value, int left, int after, int kept)
    {
        final int first = line[left];
        final int smooth = first + ((line[left + CHANNELS] - first) * after >> SQUARE_SHIFT);
        final int added = Math.min(CHANNEL, smooth >> ONE_SHIFT);
        return (value + (added * (ONE - value) >> ONE_SHIFT)) * kept >> ONE_SHIFT;
    }
}
