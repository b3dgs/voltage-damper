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
 * A place of the board where a component can stand.
 * 
 * @param id The reference printed next to it, unique on the board.
 * @param x The left cell.
 * @param y The bottom cell.
 * @param size Its size.
 * @param turned <code>true</code> if it lies a quarter turn counter-clockwise.
 */
public record Footprint(String id, int x, int y, FootprintSize size, boolean turned)
{
    /**
     * Get the width, as it lies on the board.
     * 
     * @return The width in cells.
     */
    public int width()
    {
        return turned ? size.getHeight() : size.getWidth();
    }

    /**
     * Get the height, as it lies on the board.
     * 
     * @return The height in cells.
     */
    public int height()
    {
        return turned ? size.getWidth() : size.getHeight();
    }

    /**
     * Get the horizontal center.
     * 
     * @return The center in cells.
     */
    public double getCenterX()
    {
        return x + width() / 2.0;
    }

    /**
     * Get the vertical center.
     * 
     * @return The center in cells.
     */
    public double getCenterY()
    {
        return y + height() / 2.0;
    }

    /**
     * Check if a place is on the footprint, or around it.
     * 
     * @param placeX The place, horizontally, in cells.
     * @param placeY The place, vertically, in cells.
     * @param margin What is added around the footprint, in cells.
     * @return <code>true</code> if it is.
     */
    public boolean contains(double placeX, double placeY, double margin)
    {
        return Math.abs(placeX - getCenterX()) <= width() / 2.0 + margin
               && Math.abs(placeY - getCenterY()) <= height() / 2.0 + margin;
    }

    /**
     * Get the distance from a place to the nearest point of the footprint.
     * 
     * @param placeX The place, horizontally, in cells.
     * @param placeY The place, vertically, in cells.
     * @return The distance in cells, 0 on the footprint.
     */
    public double getDistance(double placeX, double placeY)
    {
        final double dx = Math.max(0.0, Math.abs(placeX - getCenterX()) - width() / 2.0);
        final double dy = Math.max(0.0, Math.abs(placeY - getCenterY()) - height() / 2.0);
        return Math.sqrt(dx * dx + dy * dy);
    }
}
