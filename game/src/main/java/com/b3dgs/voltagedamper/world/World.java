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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.pathfinding.CostField;
import com.b3dgs.lionengine.pathfinding.GoalArea;
import com.b3dgs.lionengine.pathfinding.GoalReach;
import com.b3dgs.lionengine.pathfinding.GridMoves;
import com.b3dgs.lionengine.pathfinding.GridPathFinder;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.UnitStart;
import com.b3dgs.voltagedamper.power.PowerGrid;

/**
 * The state of a match on a board: the grid of power of the player and its units. It changes only by an order, by a
 * relay switched, and in {@link #update(double)}: the same ones at the same steps give the same match everywhere.
 */
public final class World
{
    /** No unit. */
    public static final int NONE = -1;
    /** The center of a cell. */
    private static final double CENTER = 0.5;

    /** The grid of power. */
    private final PowerGrid grid;
    /** The ground. */
    private final Ground ground;
    /** The search of the paths. */
    private final GridPathFinder finder;
    /** The cells a unit can reach. */
    private final CostField reached;
    /** The units. */
    private final List<Unit> units = new ArrayList<>();

    /**
     * Create the match at its start.
     * 
     * @param board The board.
     */
    public World(Board board)
    {
        super();
        final int cells = board.width() * board.height();
        grid = new PowerGrid(board);
        ground = new Ground(board);
        finder = new GridPathFinder(board.width(), board.height(), GridMoves.EIGHT);
        reached = new CostField(board.width(), board.height(), GridMoves.EIGHT, 1);
        for (final UnitStart start : board.units())
        {
            units.add(new Unit(start, cells, grid.isInField(start.x() + CENTER, start.y() + CENTER)));
        }
    }

    /**
     * Advance the match by one fixed step.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(double stepSeconds)
    {
        for (int i = 0; i < units.size(); i++)
        {
            final Unit unit = units.get(i);
            unit.charge(grid.isInField(unit.getX(), unit.getY()), stepSeconds);
            unit.move(stepSeconds);
        }
    }

    /**
     * Order a unit to go to a place, or to the nearest free cell it can reach from there. Only a unit in a field of
     * power obeys. The place can be out of the field: the unit goes there and is left without control.
     * 
     * @param unit The rank of the unit.
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @return <code>true</code> if the unit obeys.
     */
    public boolean order(int unit, double x, double y)
    {
        final Unit ordered = units.get(unit);
        boolean obeys = false;
        if (grid.isInField(ordered.getX(), ordered.getY()))
        {
            final int goal = findFree(unit, x, y);
            obeys = goal != NONE
                    && finder.find(ground,
                                   (int) ordered.getX(),
                                   (int) ordered.getY(),
                                   goal % ground.getWidth(),
                                   goal / ground.getWidth(),
                                   ordered.getPath());
            if (obeys)
            {
                ordered.follow();
            }
        }
        return obeys;
    }

    /**
     * Find the unit nearest to a place.
     * 
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @param reach How far a unit is still found, in cells.
     * @return The rank of the unit, {@link #NONE} if none.
     */
    public int findUnit(double x, double y, double reach)
    {
        int nearest = NONE;
        double best = reach * reach;
        for (int i = 0; i < units.size(); i++)
        {
            final double dx = units.get(i).getX() - x;
            final double dy = units.get(i).getY() - y;
            final double distance = dx * dx + dy * dy;
            if (distance <= best)
            {
                best = distance;
                nearest = i;
            }
        }
        return nearest;
    }

    /**
     * Get the grid of power.
     * 
     * @return The grid.
     */
    public PowerGrid getGrid()
    {
        return grid;
    }

    /**
     * Get the number of units.
     * 
     * @return The count.
     */
    public int getUnitCount()
    {
        return units.size();
    }

    /**
     * Get a unit.
     * 
     * @param unit Its rank.
     * @return The unit.
     */
    public Unit getUnit(int unit)
    {
        return units.get(unit);
    }

    /**
     * Find the cell nearest to a place where a unit can go and where no other unit stands or goes.
     * 
     * @param unit The rank of the unit.
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @return The cell, row after row, {@link #NONE} if none.
     */
    private int findFree(int unit, double x, double y)
    {
        final Unit ordered = units.get(unit);
        reached.clearSources();
        reached.addSource(new GoalArea((int) ordered.getX(), (int) ordered.getY(), 1, 1, GoalReach.INSIDE));
        reached.compute(ground);
        int nearest = NONE;
        double best = Double.MAX_VALUE;
        for (int cellY = 0; cellY < ground.getHeight(); cellY++)
        {
            for (int cellX = 0; cellX < ground.getWidth(); cellX++)
            {
                final double dx = cellX + CENTER - x;
                final double dy = cellY + CENTER - y;
                final double distance = dx * dx + dy * dy;
                if (distance < best
                    && ground.isPassable(cellX, cellY)
                    && !isTaken(unit, cellX, cellY)
                    && reached.isReached(cellX, cellY))
                {
                    best = distance;
                    nearest = cellY * ground.getWidth() + cellX;
                }
            }
        }
        return nearest;
    }

    /**
     * Check if another unit stands in a cell, or goes there.
     * 
     * @param unit The rank of the unit that wants the cell.
     * @param cellX The cell, horizontally.
     * @param cellY The cell, vertically.
     * @return <code>true</code> if the cell is taken.
     */
    private boolean isTaken(int unit, int cellX, int cellY)
    {
        boolean taken = false;
        for (int i = 0; i < units.size() && !taken; i++)
        {
            if (i != unit)
            {
                final Unit other = units.get(i);
                final int last = other.getPathLength() - 1;
                final double x = other.isMoving() ? other.getPathX(last) : other.getX();
                final double y = other.isMoving() ? other.getPathY(last) : other.getY();
                taken = (int) x == cellX && (int) y == cellY;
            }
        }
        return taken;
    }
}
