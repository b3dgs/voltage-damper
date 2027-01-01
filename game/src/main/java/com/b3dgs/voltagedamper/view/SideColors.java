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

import com.b3dgs.voltagedamper.board.Side;

/**
 * The colors of the two players, the same in every theme: far enough from each other, and from the boards, for every
 * eye.
 */
final class SideColors
{
    /** Color of the player. */
    static final int PLAYER = 0xFF60F0FF;
    /** Color of the opponent. */
    static final int OPPONENT = 0xFFFF58D0;

    /**
     * Get the color of a player.
     * 
     * @param side The player.
     * @return The color.
     */
    static int get(Side side)
    {
        return side == Side.PLAYER ? PLAYER : OPPONENT;
    }

    /**
     * Private constructor.
     */
    private SideColors()
    {
        throw new UnsupportedOperationException();
    }
}
