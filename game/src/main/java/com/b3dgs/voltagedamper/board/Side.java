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
 * The two players of a match, on the same rules.
 */
public enum Side
{
    /** The one who plays on this device. */
    PLAYER("player"),
    /** The one it plays against. */
    OPPONENT("opponent");

    /** The name in the file of a board. */
    private final String name;

    /**
     * Create the side.
     * 
     * @param name The name in the file of a board.
     */
    Side(String name)
    {
        this.name = name;
    }

    /**
     * Get the side of a name.
     * 
     * @param name The name in the file of a board.
     * @return The side.
     * @throws IllegalArgumentException If there is none of this name.
     */
    public static Side of(String name)
    {
        for (final Side side : values())
        {
            if (side.name.equals(name))
            {
                return side;
            }
        }
        throw new IllegalArgumentException("Unknown side: " + name);
    }

    /**
     * Get the one it plays against.
     * 
     * @return The other side.
     */
    public Side getOther()
    {
        return this == PLAYER ? OPPONENT : PLAYER;
    }
}
