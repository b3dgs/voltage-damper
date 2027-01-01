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
package com.b3dgs.voltagedamper.world;

import com.b3dgs.lionengine.pathfinding.CostGrid;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.Footprint;

/**
 * The ground the units move on: every cell of the board but those of the footprints, empty or not, so that no unit is
 * ever in the way of a component.
 */
final class Ground implements CostGrid
{
    /** The width in cells. */
    private final int width;
    /** The height in cells. */
    private final int height;
    /** The cells of the footprints, row after row. */
    private final boolean[] blocked;

    /**
     * Create the ground of a board.
     * 
     * @param board The board.
     */
    Ground(Board board)
    {
        super();
        width = board.width();
        height = board.height();
        blocked = new boolean[width * height];
        for (final Footprint footprint : board.footprints())
        {
            for (int i = 0; i < footprint.width() * footprint.height(); i++)
            {
                final int x = footprint.x() + i % footprint.width();
                final int y = footprint.y() + i / footprint.width();
                blocked[y * width + x] = true;
            }
        }
    }

    @Override
    public int getWidth()
    {
        return width;
    }

    @Override
    public int getHeight()
    {
        return height;
    }

    @Override
    public boolean isPassable(int x, int y)
    {
        final boolean inside = x >= 0 && x < width && y >= 0 && y < height;
        return inside && !blocked[y * width + x];
    }
}
