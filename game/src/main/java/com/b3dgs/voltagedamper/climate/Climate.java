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

import java.util.List;

import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.Zone;

/**
 * The heat, the humidity and the light of a board, which its cells hold. What warms a place warms its surroundings,
 * and the board cools by itself. A humid zone dries where it is warm, and its water comes back once it is cool. A zone
 * is lit by the outside, or by a powered light-emitting diode. The state changes only in {@link #warm}, {@link #cool},
 * {@link #light} and {@link #update}, which give the same bits on every system.
 */
public final class Climate
{
    /** Temperature of a board at rest, in degrees Celsius. */
    public static final double AMBIENT = 25.0;
    /** Temperature from which a place is hot, in degrees Celsius. */
    public static final double HOT = 60.0;
    /** Temperature from which the water dries, in degrees Celsius. */
    public static final double DRYING = 32.0;
    /** Water from which a place is humid, 1 for all it can hold. */
    public static final double HUMID = 0.5;
    /** Radius of what a light-emitting diode lights, in cells. */
    public static final double LAMP = 4.0;
    /** Time between two changes of the heat and of the water, in seconds. */
    public static final double BEAT = 0.25;
    /** Share of the difference with its neighbors that a cell takes from each of them, per second. */
    private static final double SPREAD = 0.7;
    /** Share of its heat that a cell loses, per second. */
    private static final double LOSS = 0.07;
    /** Water that dries, per second and per degree over {@link #DRYING}. */
    private static final double DRY = 0.008;
    /** Water that comes back to a cool place, per second. */
    private static final double SEEP = 0.02;
    /** Width of the edge of a humid zone, where the water goes from all to none, in cells. */
    private static final double SHORE = 2.0;
    /** Center of a cell. */
    private static final double CENTER = 0.5;

    /** Width of the board in cells. */
    private final int width;
    /** Height of the board in cells. */
    private final int height;
    /** Degrees of each cell over the board at rest, row by row from the bottom. */
    private double[] heats;
    /** The same after the next change. */
    private double[] nexts;
    /** Water of each cell. */
    private final double[] waters;
    /** Water of each cell on the board at rest. */
    private final double[] springs;
    /** What the outside lights. */
    private final List<Zone> windows;
    /** The footprints, which can hold a light-emitting diode. */
    private final List<Footprint> footprints;
    /** Whether a powered light-emitting diode stands on each footprint. */
    private final boolean[] lamps;

    /**
     * Create the climate of a board at rest.
     * 
     * @param board The board.
     */
    public Climate(Board board)
    {
        super();
        width = board.width();
        height = board.height();
        heats = new double[width * height];
        nexts = new double[heats.length];
        waters = new double[heats.length];
        springs = new double[heats.length];
        windows = board.ambience().lit();
        footprints = board.footprints();
        lamps = new boolean[footprints.size()];
        for (int i = 0; i < springs.length; i++)
        {
            for (final Zone zone : board.ambience().humid())
            {
                final int row = i / width;
                final double depth = zone.getDepth(i % width + CENTER, row + CENTER);
                springs[i] = Math.max(springs[i], limit(CENTER + depth / SHORE, 1.0));
            }
            waters[i] = springs[i];
        }
    }

    /**
     * Warm a footprint and what is around it, the same for each cell.
     * 
     * @param footprint The footprint.
     * @param margin How far around it, in cells.
     * @param heat The heat, in degrees times cells.
     */
    public void warm(Footprint footprint, int margin, double heat)
    {
        final int left = Math.max(0, footprint.x() - margin);
        final int right = Math.min(width, footprint.x() + footprint.width() + margin);
        final int bottom = Math.max(0, footprint.y() - margin);
        final int top = Math.min(height, footprint.y() + footprint.height() + margin);
        final double part = heat / ((right - left) * (top - bottom));
        for (int y = bottom; y < top; y++)
        {
            for (int x = left; x < right; x++)
            {
                heats[y * width + x] += part;
            }
        }
    }

    /**
     * Warm the cell of a place.
     * 
     * @param x The horizontal place, in cells.
     * @param y The vertical place, in cells.
     * @param heat The heat, in degrees.
     */
    public void warm(double x, double y, double heat)
    {
        heats[find(x, y)] += heat;
    }

    /**
     * Take a part of the heat of a footprint and of what is around it.
     * 
     * @param footprint The footprint.
     * @param margin How far around it, in cells.
     * @param share The share taken, from 0 to 1.
     * @return The temperature of the hottest cell before, in degrees Celsius.
     */
    public double cool(Footprint footprint, int margin, double share)
    {
        final int right = Math.min(width, footprint.x() + footprint.width() + margin);
        final int top = Math.min(height, footprint.y() + footprint.height() + margin);
        double most = 0.0;
        for (int y = Math.max(0, footprint.y() - margin); y < top; y++)
        {
            for (int x = Math.max(0, footprint.x() - margin); x < right; x++)
            {
                most = Math.max(most, heats[y * width + x]);
                heats[y * width + x] *= 1.0 - share;
            }
        }
        return AMBIENT + most;
    }

    /**
     * Turn the light-emitting diode of a footprint on or off.
     * 
     * @param footprint The rank of the footprint on the board.
     * @param on <code>true</code> if one stands there and is powered.
     */
    public void light(int footprint, boolean on)
    {
        lamps[footprint] = on;
    }

    /**
     * Spread the heat and change the water, for the time of a {@link #BEAT}.
     */
    public void update()
    {
        for (int i = 0; i < heats.length; i++)
        {
            final int x = i % width;
            final int y = i / width;
            final double heat = heats[i];
            double around = 0.0;
            around += x > 0 ? heats[i - 1] - heat : 0.0;
            around += x < width - 1 ? heats[i + 1] - heat : 0.0;
            around += y > 0 ? heats[i - width] - heat : 0.0;
            around += y < height - 1 ? heats[i + width] - heat : 0.0;
            nexts[i] = heat + BEAT * (SPREAD * around - LOSS * heat);
            if (springs[i] > 0.0)
            {
                final double over = AMBIENT + heat - DRYING;
                final double water = waters[i] + BEAT * (over > 0.0 ? -DRY * over : SEEP);
                waters[i] = limit(water, springs[i]);
            }
        }
        final double[] old = heats;
        heats = nexts;
        nexts = old;
    }

    /**
     * Get the temperature of a place.
     * 
     * @param x The horizontal place, in cells.
     * @param y The vertical place, in cells.
     * @return The temperature in degrees Celsius.
     */
    public double getTemperature(double x, double y)
    {
        return AMBIENT + heats[find(x, y)];
    }

    /**
     * Get the temperature of a footprint, the mean one of its cells.
     * 
     * @param footprint The footprint.
     * @return The temperature in degrees Celsius.
     */
    public double getTemperature(Footprint footprint)
    {
        return AMBIENT + getMean(footprint, heats);
    }

    /**
     * Check if a place is hot.
     * 
     * @param x The horizontal place, in cells.
     * @param y The vertical place, in cells.
     * @return <code>true</code> if it is.
     */
    public boolean isHot(double x, double y)
    {
        return getTemperature(x, y) >= HOT;
    }

    /**
     * Get the water of a place.
     * 
     * @param x The horizontal place, in cells.
     * @param y The vertical place, in cells.
     * @return The water, from 0 for none to 1, humid from {@link #HUMID}.
     */
    public double getWater(double x, double y)
    {
        return waters[find(x, y)];
    }

    /**
     * Check if a footprint is humid, by the mean water of its cells.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if it is.
     */
    public boolean isHumid(Footprint footprint)
    {
        return getMean(footprint, waters) >= HUMID;
    }

    /**
     * Check if a place is lit, by the outside or by a light-emitting diode.
     * 
     * @param x The horizontal place, in cells.
     * @param y The vertical place, in cells.
     * @return <code>true</code> if it is.
     */
    public boolean isLit(double x, double y)
    {
        boolean lit = false;
        for (int i = 0; i < windows.size() && !lit; i++)
        {
            lit = windows.get(i).getDepth(x, y) >= 0.0;
        }
        for (int i = 0; i < lamps.length && !lit; i++)
        {
            if (lamps[i])
            {
                final double dx = x - footprints.get(i).getCenterX();
                final double dy = y - footprints.get(i).getCenterY();
                lit = dx * dx + dy * dy <= LAMP * LAMP;
            }
        }
        return lit;
    }

    /**
     * Check if a powered light-emitting diode stands on a footprint.
     * 
     * @param footprint The rank of the footprint on the board.
     * @return <code>true</code> if one does.
     */
    public boolean isLamp(int footprint)
    {
        return lamps[footprint];
    }

    /**
     * Get what the outside lights.
     * 
     * @return The zones.
     */
    public List<Zone> getWindows()
    {
        return windows;
    }

    /**
     * Keep a value between 0 and the most it can be.
     * 
     * @param value The value.
     * @param most The most it can be.
     * @return The value kept.
     */
    private static double limit(double value, double most)
    {
        final double kept;
        if (value < 0.0)
        {
            kept = 0.0;
        }
        else
        {
            kept = value > most ? most : value;
        }
        return kept;
    }

    /**
     * Get the cell of a place, the nearest one for a place out of the board.
     * 
     * @param x The horizontal place, in cells.
     * @param y The vertical place, in cells.
     * @return The rank of the cell.
     */
    private int find(double x, double y)
    {
        final int column = (int) limit(x, width - 1.0);
        final int row = (int) limit(y, height - 1.0);
        return row * width + column;
    }

    /**
     * Get the mean of what the cells of a footprint hold.
     * 
     * @param footprint The footprint.
     * @param values What each cell holds.
     * @return The mean.
     */
    private double getMean(Footprint footprint, double[] values)
    {
        double sum = 0.0;
        for (int y = footprint.y(); y < footprint.y() + footprint.height(); y++)
        {
            for (int x = footprint.x(); x < footprint.x() + footprint.width(); x++)
            {
                sum += values[y * width + x];
            }
        }
        return sum / (footprint.width() * footprint.height());
    }
}
