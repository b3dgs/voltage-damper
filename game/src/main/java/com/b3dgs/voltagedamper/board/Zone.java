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
 * A round place of the board that is wet, or that a light of the outside reaches.
 * 
 * @param x The horizontal place of its center, in cells.
 * @param y The vertical place of its center, in cells.
 * @param radius Its radius, in cells.
 */
public record Zone(double x, double y, double radius)
{
    /**
     * Create the zone.
     * 
     * @throws IllegalArgumentException If the radius is not positive.
     */
    public Zone
    {
        if (radius <= 0.0)
        {
            throw new IllegalArgumentException("A zone has a radius: " + radius);
        }
    }

    /**
     * Get the distance from its edge to a place, inwards.
     * 
     * @param placeX The horizontal place, in cells.
     * @param placeY The vertical place, in cells.
     * @return The distance in cells, below 0 out of the zone.
     */
    public double getDepth(double placeX, double placeY)
    {
        final double dx = placeX - x;
        final double dy = placeY - y;
        return radius - Math.sqrt(dx * dx + dy * dy);
    }
}
