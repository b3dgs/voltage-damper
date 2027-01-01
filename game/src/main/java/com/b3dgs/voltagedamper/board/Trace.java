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

/**
 * A copper trace: a line of segments the current follows from its first point to its last.
 */
public final class Trace
{
    /** Number of values of a point. */
    private static final int POINT = 2;
    /** The fewest values of the points of a trace: two points. */
    public static final int MIN_VALUES = 2 * POINT;

    /** The width in cells. */
    private final double width;
    /** The points, x then y of each one, in cells. */
    private final double[] points;
    /** The length from the first point to each point, in cells. */
    private final double[] lengths;

    /**
     * Create the trace.
     * 
     * @param width The width in cells.
     * @param points The points, x then y of each one, in cells: two points at least.
     * @throws IllegalArgumentException If the points are not pairs or fewer than two.
     */
    public Trace(double width, double[] points)
    {
        super();
        if (points.length < MIN_VALUES || points.length % POINT != 0)
        {
            throw new IllegalArgumentException("A trace has two points at least: " + points.length + " value(s)");
        }
        this.width = width;
        this.points = points.clone();
        lengths = new double[points.length / POINT];
        for (int i = 1; i < lengths.length; i++)
        {
            final double dx = points[i * POINT] - points[(i - 1) * POINT];
            final double dy = points[i * POINT + 1] - points[(i - 1) * POINT + 1];
            lengths[i] = lengths[i - 1] + Math.sqrt(dx * dx + dy * dy);
        }
    }

    /**
     * Get the width.
     * 
     * @return The width in cells.
     */
    public double getWidth()
    {
        return width;
    }

    /**
     * Get the length.
     * 
     * @return The length in cells.
     */
    public double getLength()
    {
        return lengths[lengths.length - 1];
    }

    /**
     * Get the horizontal place of a point of the trace.
     * 
     * @param distance The distance from the first point, in cells, kept between the ends.
     * @return The place in cells.
     */
    public double getX(double distance)
    {
        return locate(distance, 0);
    }

    /**
     * Get the vertical place of a point of the trace.
     * 
     * @param distance The distance from the first point, in cells, kept between the ends.
     * @return The place in cells.
     */
    public double getY(double distance)
    {
        return locate(distance, 1);
    }

    /**
     * Get one coordinate of a point of the trace.
     * 
     * @param distance The distance from the first point, in cells.
     * @param axis 0 for x, 1 for y.
     * @return The coordinate in cells.
     */
    private double locate(double distance, int axis)
    {
        double value = distance <= 0.0 ? points[axis] : points[points.length - POINT + axis];
        for (int i = 1; distance > 0.0 && i < lengths.length; i++)
        {
            if (distance < lengths[i])
            {
                final double share = (distance - lengths[i - 1]) / (lengths[i] - lengths[i - 1]);
                final double from = points[(i - 1) * POINT + axis];
                value = from + (points[i * POINT + axis] - from) * share;
                break;
            }
        }
        return value;
    }
}
