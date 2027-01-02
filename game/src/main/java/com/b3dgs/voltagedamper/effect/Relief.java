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

/**
 * Where the relief of a picture is.
 * 
 * @param texture The texture of the normal map.
 * @param x The left of the picture in the texture, in pixels.
 * @param y The top of the picture in the texture, in pixels.
 * @param width The width of the texture, in pixels.
 * @param height The height of the texture, in pixels.
 * @param large <code>true</code> for a picture that fills the frame, which shines on a GPU only.
 */
public record Relief(int texture, int x, int y, int width, int height, boolean large)
{
    /**
     * Create the relief of a square of the board, alone in its texture.
     * 
     * @param texture The texture of the normal map.
     * @param side The side of the texture, in pixels.
     * @return The relief.
     */
    public static Relief ofSquare(int texture, int side)
    {
        return new Relief(texture, 0, 0, side, side, true);
    }

    /**
     * Create the relief of a component of a sheet.
     * 
     * @param texture The texture of the normal map.
     * @param x The left of the component in the sheet, in pixels.
     * @param y The top of the component in the sheet, in pixels.
     * @param width The width of the sheet, in pixels.
     * @param height The height of the sheet, in pixels.
     * @return The relief.
     */
    public static Relief ofPart(int texture, int x, int y, int width, int height)
    {
        return new Relief(texture, x, y, width, height, false);
    }
}
