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
package com.b3dgs.voltagedamper.view;

/**
 * The colors of a board: those of its pictures, drawn for it under its name, of its lights and of its interface.
 * 
 * @param name The name, a part of the names of the pictures of a board.
 * @param mask The color of the solder mask, the one the interface shows the theme with, as {@code 0xRRGGBB}.
 * @param bench The color of the bench around the board, as {@code 0xRRGGBB}.
 * @param ambient The light of the whole scene, as {@code 0xRRGGBB}.
 * @param lamp The color of the lamp over the view, as {@code 0xRRGGBB}.
 * @param power The color of a pulse of power, as {@code 0xRRGGBB}.
 * @param signal The color of a pulse of signal, as {@code 0xRRGGBB}.
 * @param accent The color of the borders of the choices, as {@code 0xRRGGBB}.
 * @param display The color of what the displays of the interface light, the one seen the best over the mask, as
 *            {@code 0xRRGGBB}.
 */
public record Theme(String name, int mask, int bench, int ambient, int lamp, int power, int signal, int accent,
                    int display)
{
    /** What makes a color opaque. */
    private static final int OPAQUE = 0xFF000000;

    /**
     * Get a color as an opaque one.
     * 
     * @param color The color, as {@code 0xRRGGBB}.
     * @return The color, as {@code 0xAARRGGBB}.
     */
    public static int opaque(int color)
    {
        return OPAQUE | color;
    }
}
