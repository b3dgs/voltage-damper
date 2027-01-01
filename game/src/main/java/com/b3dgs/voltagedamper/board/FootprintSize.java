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
 * The sizes of a footprint, which say how heavy a component it takes.
 */
public enum FootprintSize
{
    /** A light component: a relay diode. */
    SMALL(2, 1),
    /** A medium component: a capacitor. */
    MEDIUM(2, 2),
    /** A heavy component: a Transformer. */
    LARGE(4, 4);

    /** The width in cells, not turned. */
    private final int width;
    /** The height in cells, not turned. */
    private final int height;

    /**
     * Create the size.
     * 
     * @param width The width in cells, not turned.
     * @param height The height in cells, not turned.
     */
    FootprintSize(int width, int height)
    {
        this.width = width;
        this.height = height;
    }

    /**
     * Get the width of a footprint of this size, not turned.
     * 
     * @return The width in cells.
     */
    public int getWidth()
    {
        return width;
    }

    /**
     * Get the height of a footprint of this size, not turned.
     * 
     * @return The height in cells.
     */
    public int getHeight()
    {
        return height;
    }
}
