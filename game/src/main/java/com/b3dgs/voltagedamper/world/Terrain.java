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

import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.Placement;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.climate.Climate;
import com.b3dgs.voltagedamper.power.Layout;
import com.b3dgs.voltagedamper.power.PowerGrid;

/**
 * What the two players share: what stands on the board, the copper in it, what is being soldered, the units of both
 * and their ways. A unit keeps its rank for the whole match, once lost too.
 */
final class Terrain
{
    /** What stands on the footprints. */
    private final Layout layout;
    /** The units of both players, those lost included. */
    private final List<Unit> units = new ArrayList<>();
    /** The ways of the units. */
    private final Router router;
    /** The heat, the humidity and the light of the board. */
    private final Climate climate;
    /** The copper left in the component of each footprint. */
    private final int[] deposits;
    /** The component being soldered on each footprint, <code>null</code> for none. */
    private final Site[] sites;
    /** The number of cells of the board. */
    private final int cells;

    /**
     * Create what is on a board at the start, without the units.
     * 
     * @param board The board.
     * @throws IllegalArgumentException If a component of a player is unknown.
     */
    Terrain(Board board)
    {
        super();
        cells = board.width() * board.height();
        layout = new Layout(board);
        router = new Router(board, units);
        climate = new Climate(board);
        deposits = new int[layout.size()];
        sites = new Site[layout.size()];
        for (final Placement placement : board.placements())
        {
            deposits[board.footprints().indexOf(placement.footprint())] = placement.copper();
        }
    }

    /**
     * Get what stands on the footprints.
     * 
     * @return The layout.
     */
    Layout getLayout()
    {
        return layout;
    }

    /**
     * Get the units of both players.
     * 
     * @return The units, those lost included.
     */
    List<Unit> getUnits()
    {
        return units;
    }

    /**
     * Get the ways of the units.
     * 
     * @return The router.
     */
    Router getRouter()
    {
        return router;
    }

    /**
     * Get the heat, the humidity and the light of the board.
     * 
     * @return The climate.
     */
    Climate getClimate()
    {
        return climate;
    }

    /**
     * Get the number of cells of the board.
     * 
     * @return The count.
     */
    int getCells()
    {
        return cells;
    }

    /**
     * Get the copper left in the component of a footprint.
     * 
     * @param footprint The footprint.
     * @return The copper, 0 if none.
     */
    int getDeposit(int footprint)
    {
        return deposits[footprint];
    }

    /**
     * Find the copper nearest to a unit by its way, with a free place beside it in the field.
     * 
     * @param unit The unit.
     * @param range How far from the component the unit stands, in cells.
     * @param grid The grid of power.
     * @return The footprint, {@link PowerGrid#NONE} if none.
     */
    int findCopper(Unit unit, double range, PowerGrid grid)
    {
        return router.findCopper(unit, deposits, range, grid);
    }

    /**
     * Take copper from the component of a footprint.
     * 
     * @param footprint The footprint.
     * @param most The most to take.
     * @return What was taken.
     */
    int extract(int footprint, int most)
    {
        final int extracted = Math.min(most, deposits[footprint]);
        deposits[footprint] -= extracted;
        return extracted;
    }

    /**
     * Get the component being soldered on a footprint.
     * 
     * @param footprint The footprint.
     * @return The site, <code>null</code> if none.
     */
    Site getSite(int footprint)
    {
        return sites[footprint];
    }

    /**
     * Set the component being soldered on a footprint.
     * 
     * @param footprint The footprint.
     * @param site The site, <code>null</code> for none.
     */
    void setSite(int footprint, Site site)
    {
        sites[footprint] = site;
    }

    /**
     * Check if a target stands and can be fought: a unit, a component, or one whose soldering has begun.
     * 
     * @param target The target.
     * @param side The player it must belong to.
     * @return <code>true</code> if it does.
     */
    boolean isStanding(int target, Side side)
    {
        final boolean standing;
        if (Target.isUnit(target))
        {
            final Unit unit = units.get(Target.getUnit(target));
            standing = !unit.isLost() && unit.getSide() == side;
        }
        else if (target == Target.NONE)
        {
            standing = false;
        }
        else
        {
            final Site site = sites[target];
            standing = layout.getSide(target) == side
                       || site != null && site.getSide() == side && site.getProgress() > 0.0;
        }
        return standing;
    }

    /**
     * Check if a target is a unit without charge that a Smelter can melt.
     * 
     * @param target The target.
     * @param side The player it must belong to.
     * @return <code>true</code> if it is.
     */
    boolean isMeltable(int target, Side side)
    {
        return Target.isUnit(target) && isStanding(target, side) && units.get(Target.getUnit(target)).isDormant();
    }

    /**
     * Get the distance from a place to a target.
     * 
     * @param target The target.
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @return The distance in cells, to the center of a unit or to the edge of a footprint.
     */
    double getDistance(int target, double x, double y)
    {
        final double distance;
        if (Target.isUnit(target))
        {
            distance = Math.sqrt(units.get(Target.getUnit(target)).getSquare(x, y));
        }
        else
        {
            distance = layout.getFootprint(target).getDistance(x, y);
        }
        return distance;
    }

    /**
     * Get the center of a target, horizontally.
     * 
     * @param target The target.
     * @return The place in cells.
     */
    double getX(int target)
    {
        return Target.isUnit(target) ? units.get(Target.getUnit(target)).getX()
                                     : layout.getFootprint(target).getCenterX();
    }

    /**
     * Get the center of a target, vertically.
     * 
     * @param target The target.
     * @return The place in cells.
     */
    double getY(int target)
    {
        return Target.isUnit(target) ? units.get(Target.getUnit(target)).getY()
                                     : layout.getFootprint(target).getCenterY();
    }

    /**
     * Send a unit to the nearest free cell from where a target is within a distance.
     * 
     * @param unit The unit.
     * @param target The target.
     * @param range The distance, in cells.
     * @param grid The grid whose field holds the cell if it can, <code>null</code> for a cell anywhere.
     * @return <code>true</code> if there is a way, which the unit follows.
     */
    boolean send(Unit unit, int target, double range, PowerGrid grid)
    {
        final boolean isUnit = Target.isUnit(target);
        final double wide = isUnit ? 0.0 : layout.getFootprint(target).width() / 2.0;
        final double high = isUnit ? 0.0 : layout.getFootprint(target).height() / 2.0;
        return router.send(unit, router.findWithin(unit, getX(target), getY(target), wide, high, range, grid));
    }
}
