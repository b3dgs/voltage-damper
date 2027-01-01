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

import java.util.List;

import com.b3dgs.lionengine.pathfinding.CostField;
import com.b3dgs.lionengine.pathfinding.GoalArea;
import com.b3dgs.lionengine.pathfinding.GoalReach;
import com.b3dgs.lionengine.pathfinding.GridMoves;
import com.b3dgs.lionengine.pathfinding.GridPathFinder;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.power.PowerGrid;

/**
 * Finds where the units go and by which way: around the footprints, to a cell where no other unit stands or goes.
 */
final class Router
{
    /** No cell. */
    static final int NONE = -1;
    /** The center of a cell. */
    static final double CENTER = 0.5;

    /** The ground. */
    private final Ground ground;
    /** The search of the paths. */
    private final GridPathFinder finder;
    /** The cells a unit can reach. */
    private final CostField reached;
    /** The units. */
    private final List<Unit> units;

    /**
     * Create the router.
     * 
     * @param board The board.
     * @param units The units, which the match adds to.
     */
    Router(Board board, List<Unit> units)
    {
        super();
        this.units = units;
        ground = new Ground(board);
        finder = new GridPathFinder(board.width(), board.height(), GridMoves.EIGHT);
        reached = new CostField(board.width(), board.height(), GridMoves.EIGHT, 1);
    }

    /**
     * Get a cell, horizontally.
     * 
     * @param cell The cell, row after row.
     * @return Its column.
     */
    int getX(int cell)
    {
        return cell % ground.getWidth();
    }

    /**
     * Get a cell, vertically.
     * 
     * @param cell The cell, row after row.
     * @return Its row.
     */
    int getY(int cell)
    {
        return cell / ground.getWidth();
    }

    /**
     * Write the shortest way to a cell in the path of a unit.
     * 
     * @param unit The unit.
     * @param cell The cell, {@link #NONE} for none.
     * @return <code>true</code> if there is a way, which the unit follows.
     */
    boolean send(Unit unit, int cell)
    {
        final boolean sent = cell != NONE
                             && finder.find(ground,
                                            (int) unit.getX(),
                                            (int) unit.getY(),
                                            getX(cell),
                                            getY(cell),
                                            unit.getPath());
        if (sent)
        {
            unit.follow();
        }
        return sent;
    }

    /**
     * Find the cell nearest to a place that a unit can reach and where no other unit stands or goes.
     * 
     * @param unit The unit.
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @return The cell, row after row, {@link #NONE} if none.
     */
    int findFree(Unit unit, double x, double y)
    {
        reach(unit);
        int nearest = NONE;
        double best = Double.MAX_VALUE;
        for (int cellY = 0; cellY < ground.getHeight(); cellY++)
        {
            for (int cellX = 0; cellX < ground.getWidth(); cellX++)
            {
                final double dx = cellX + CENTER - x;
                final double dy = cellY + CENTER - y;
                final double distance = dx * dx + dy * dy;
                if (distance < best && isFree(unit, cellX, cellY) && reached.isReached(cellX, cellY))
                {
                    best = distance;
                    nearest = cellY * ground.getWidth() + cellX;
                }
            }
        }
        return nearest;
    }

    /**
     * Find the cell along a footprint with the shortest way for a unit, where no other unit stands or goes.
     * 
     * @param unit The unit.
     * @param footprint The footprint.
     * @return The cell, row after row, {@link #NONE} if none.
     */
    int findBeside(Unit unit, Footprint footprint)
    {
        reach(unit);
        int nearest = NONE;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < getAround(footprint); i++)
        {
            final int cellX = getAroundX(footprint, i);
            final int cellY = getAroundY(footprint, i);
            final boolean free = isFree(unit, cellX, cellY) && reached.isReached(cellX, cellY);
            if (free && reached.getCost(cellX, cellY) < best)
            {
                best = reached.getCost(cellX, cellY);
                nearest = cellY * ground.getWidth() + cellX;
            }
        }
        return nearest;
    }

    /**
     * Find the cell along a footprint where a new unit comes out, in the field of power if there is one there.
     * 
     * @param footprint The footprint.
     * @param grid The grid of power.
     * @return The cell, row after row, {@link #NONE} if none.
     */
    int findExit(Footprint footprint, PowerGrid grid)
    {
        int covered = NONE;
        int dark = NONE;
        for (int i = 0; i < getAround(footprint) && covered == NONE; i++)
        {
            final int cellX = getAroundX(footprint, i);
            final int cellY = getAroundY(footprint, i);
            if (isFree(null, cellX, cellY))
            {
                final int cell = cellY * ground.getWidth() + cellX;
                if (grid.isInField(cellX + CENTER, cellY + CENTER))
                {
                    covered = cell;
                }
                else if (dark == NONE)
                {
                    dark = cell;
                }
            }
        }
        return covered == NONE ? dark : covered;
    }

    /**
     * Get the number of cells along the sides of a footprint, its corners left out.
     * 
     * @param footprint The footprint.
     * @return The count.
     */
    private static int getAround(Footprint footprint)
    {
        return 2 * (footprint.width() + footprint.height());
    }

    /**
     * Get a cell along a footprint, horizontally: those below it, then above, on its left and on its right.
     * 
     * @param footprint The footprint.
     * @param rank The rank of the cell.
     * @return The column.
     */
    private static int getAroundX(Footprint footprint, int rank)
    {
        final int width = footprint.width();
        final int offset;
        if (rank < 2 * width)
        {
            offset = rank % width;
        }
        else
        {
            offset = rank < 2 * width + footprint.height() ? -1 : width;
        }
        return footprint.x() + offset;
    }

    /**
     * Get a cell along a footprint, vertically.
     * 
     * @param footprint The footprint.
     * @param rank The rank of the cell, as for its column.
     * @return The row.
     */
    private static int getAroundY(Footprint footprint, int rank)
    {
        final int width = footprint.width();
        final int offset;
        if (rank < 2 * width)
        {
            offset = rank < width ? -1 : footprint.height();
        }
        else
        {
            offset = (rank - 2 * width) % footprint.height();
        }
        return footprint.y() + offset;
    }

    /**
     * Find all the cells a unit can reach, with the length of the way.
     * 
     * @param unit The unit.
     */
    private void reach(Unit unit)
    {
        reached.clearSources();
        reached.addSource(new GoalArea((int) unit.getX(), (int) unit.getY(), 1, 1, GoalReach.INSIDE));
        reached.compute(ground);
    }

    /**
     * Check if a unit can stop in a cell: it is on the ground, and no other unit stands or goes there.
     * 
     * @param unit The unit that wants the cell, <code>null</code> for a new one.
     * @param cellX The cell, horizontally.
     * @param cellY The cell, vertically.
     * @return <code>true</code> if it can.
     */
    private boolean isFree(Unit unit, int cellX, int cellY)
    {
        boolean free = ground.isPassable(cellX, cellY);
        for (int i = 0; i < units.size() && free; i++)
        {
            final Unit other = units.get(i);
            if (other != unit)
            {
                final int last = other.getPathLength() - 1;
                final double x = other.isMoving() ? other.getPathX(last) : other.getX();
                final double y = other.isMoving() ? other.getPathY(last) : other.getY();
                free = (int) x != cellX || (int) y != cellY;
            }
        }
        return free;
    }
}
