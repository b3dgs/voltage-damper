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
package com.b3dgs.voltagedamper.opponent;

import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.power.Layout;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;
import com.b3dgs.voltagedamper.world.Colony;
import com.b3dgs.voltagedamper.world.Site;
import com.b3dgs.voltagedamper.world.Unit;
import com.b3dgs.voltagedamper.world.World;

/**
 * What the computer knows of a match: nothing that a player does not see.
 */
final class Survey
{
    /** How far from the edge of a footprint a unit works, in cells. */
    private static final double BESIDE = 0.5;
    /** How far from its home a source is worth a Transformer, in cells: farther, it is the one of the enemy. */
    private static final double SOURCE_REACH = 25.0;

    /** The match. */
    private final World world;
    /** The side the computer plays. */
    private final Side side;
    /** What it has. */
    private final Colony colony;
    /** Its grid of power. */
    private final PowerGrid grid;
    /** Its first Transformer, {@link PowerGrid#NONE} for none. */
    private final int home;

    /**
     * Create the survey.
     * 
     * @param world The match.
     * @param side The side the computer plays.
     */
    Survey(World world, Side side)
    {
        super();
        this.world = world;
        this.side = side;
        colony = world.getColony(side);
        grid = colony.getGrid();
        home = find(side, ComponentKind.TRANSFORMER);
    }

    /**
     * Get the match.
     * 
     * @return The match.
     */
    World getWorld()
    {
        return world;
    }

    /**
     * Get the side the computer plays.
     * 
     * @return The side.
     */
    Side getSide()
    {
        return side;
    }

    /**
     * Get what the computer has.
     * 
     * @return Its colony.
     */
    Colony getColony()
    {
        return colony;
    }

    /**
     * Get the first Transformer of the computer.
     * 
     * @return Its footprint, {@link PowerGrid#NONE} if it had none at the start.
     */
    int getHome()
    {
        return home;
    }

    /**
     * Check if a unit is of the computer, obeys and has nothing to do.
     * 
     * @param unit The unit.
     * @return <code>true</code> if it is.
     */
    boolean isFree(Unit unit)
    {
        final boolean obeys = unit.getSide() == side && !unit.isLost() && unit.isControlled();
        return obeys && unit.getTarget() == Unit.NONE && !unit.isMoving();
    }

    /**
     * Find a component of a player.
     * 
     * @param owner The player.
     * @param kind The component.
     * @return Its footprint, {@link PowerGrid#NONE} if none.
     */
    int find(Side owner, ComponentKind kind)
    {
        final Layout layout = world.getLayout();
        int found = PowerGrid.NONE;
        for (int i = 0; i < layout.size() && found == PowerGrid.NONE; i++)
        {
            if (layout.getSide(i) == owner && layout.getKind(i) == kind)
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Count the components of a kind the computer has or solders.
     * 
     * @param kind The component.
     * @return The count.
     */
    int count(ComponentKind kind)
    {
        int count = 0;
        for (int i = 0; i < grid.size(); i++)
        {
            final Site site = world.getSite(i);
            if (grid.getKind(i) == kind || site != null && site.getSide() == side && site.getKind() == kind)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Count the units of a kind the computer has, but those the field must reach before they obey again.
     * 
     * @param kind The unit.
     * @return The count.
     */
    int count(UnitKind kind)
    {
        int count = 0;
        for (int i = 0; i < world.getUnitCount(); i++)
        {
            final Unit unit = world.getUnit(i);
            if (unit.getSide() == side && !unit.isLost() && unit.getKind() == kind && !isAway(unit))
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Count the chips with copper left where the units of the computer obey.
     * 
     * @return The count.
     */
    int countCopper()
    {
        int count = 0;
        for (int i = 0; i < grid.size(); i++)
        {
            if (world.getDeposit(i) > 0 && isBesideField(i))
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Find the footprint nearest to the home where a component can be built.
     * 
     * @param kind The component.
     * @param least The least distance from the home, in cells.
     * @return The footprint, {@link PowerGrid#NONE} if none.
     */
    int findPlace(ComponentKind kind, double least)
    {
        int found = PowerGrid.NONE;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < grid.size(); i++)
        {
            final double distance = getSquare(home, i);
            final boolean near = distance < best && distance >= least * least;
            if (near && !world.getLayout().isSourced(i) && colony.isBuildable(i, kind))
            {
                best = distance;
                found = i;
            }
        }
        return found;
    }

    /**
     * Find the source nearest to the home where a Transformer can be built, among those of its side of the board.
     * 
     * @return The footprint joined to the source, {@link PowerGrid#NONE} if none.
     */
    int findSource()
    {
        int found = PowerGrid.NONE;
        double best = SOURCE_REACH * SOURCE_REACH;
        for (int i = 0; i < grid.size(); i++)
        {
            if (getSquare(home, i) < best && colony.isBuildable(i, ComponentKind.TRANSFORMER))
            {
                best = getSquare(home, i);
                found = i;
            }
        }
        return found;
    }

    /**
     * Find the footprint nearest to the home where a relay would reach copper, or its dormant units, out of the field.
     * 
     * @return The footprint, {@link PowerGrid#NONE} if none.
     */
    int findExpansion()
    {
        int found = PowerGrid.NONE;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < grid.size(); i++)
        {
            if (getSquare(home, i) < best && colony.isBuildable(i, ComponentKind.RELAY) && isWorth(i))
            {
                best = getSquare(home, i);
                found = i;
            }
        }
        return found;
    }

    /**
     * Get the square of the distance between two footprints.
     * 
     * @param first The first one.
     * @param second The second one.
     * @return The square of the distance, in cells.
     */
    double getSquare(int first, int second)
    {
        return getSquare(grid.getX(first), grid.getY(first), grid.getX(second), grid.getY(second));
    }

    /**
     * Get the square of the distance between two places.
     * 
     * @param x1 The first one, horizontally, in cells.
     * @param y1 The first one, vertically, in cells.
     * @param x2 The second one, horizontally, in cells.
     * @param y2 The second one, vertically, in cells.
     * @return The square of the distance, in cells.
     */
    static double getSquare(double x1, double y1, double x2, double y2)
    {
        final double dx = x1 - x2;
        final double dy = y1 - y2;
        return dx * dx + dy * dy;
    }

    /**
     * Check if the units of the computer obey on a side of a footprint.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if they do.
     */
    boolean isBesideField(int footprint)
    {
        final Footprint area = grid.getFootprint(footprint);
        final double x = area.getCenterX();
        final double y = area.getCenterY();
        final double wide = area.width() / 2.0 + BESIDE;
        final double high = area.height() / 2.0 + BESIDE;
        return grid.isInField(x - wide, y)
               || grid.isInField(x + wide, y)
               || grid.isInField(x, y - high)
               || grid.isInField(x, y + high);
    }

    /**
     * Get the current the computer draws when all it has works at once, but a Chipset, which works for a short time.
     * 
     * @return The current, in milliamperes.
     */
    int getPeak()
    {
        int peak = 0;
        for (int i = 0; i < grid.size(); i++)
        {
            final ComponentKind kind = grid.getKind(i);
            peak += kind == null || kind == ComponentKind.CHIPSET ? 0 : kind.getDraw();
        }
        for (int i = 0; i < world.getUnitCount(); i++)
        {
            final Unit unit = world.getUnit(i);
            if (unit.getSide() == side && !unit.isLost() && !isAway(unit))
            {
                peak += unit.getKind().getDraw();
            }
        }
        return peak;
    }

    /**
     * Count the dormant units of the computer out of its field.
     * 
     * @return The count.
     */
    int countStranded()
    {
        int count = 0;
        for (int i = 0; i < world.getUnitCount(); i++)
        {
            if (isStranded(world.getUnit(i)))
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Check if a unit waits for a field to reach it: it is dormant, or stands on the charge a light gives it.
     * 
     * @param unit The unit.
     * @return <code>true</code> if it does.
     */
    private static boolean isAway(Unit unit)
    {
        final boolean lit = !unit.isControlled() && !unit.isMoving() && unit.getCharge() >= 1.0;
        return unit.isDormant() || lit;
    }

    /**
     * Check if a unit of the computer waits out of its field.
     * 
     * @param unit The unit.
     * @return <code>true</code> if it is.
     */
    private boolean isStranded(Unit unit)
    {
        final boolean away = unit.getSide() == side && !unit.isLost() && isAway(unit);
        return away && !grid.isInField(unit.getX(), unit.getY());
    }

    /**
     * Check if a relay on a footprint would reach copper or a dormant unit of the computer out of the field.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if it would.
     */
    private boolean isWorth(int footprint)
    {
        final double x = grid.getX(footprint);
        final double y = grid.getY(footprint);
        final double reach = ComponentKind.RELAY.getRadius() - 1.0;
        boolean worth = reachesCopper(footprint);
        for (int i = 0; i < world.getUnitCount() && !worth; i++)
        {
            final Unit unit = world.getUnit(i);
            worth = isStranded(unit) && getSquare(unit.getX(), unit.getY(), x, y) <= reach * reach;
        }
        return worth;
    }

    /**
     * Check if a relay on a footprint would reach copper out of the field.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if it would.
     */
    private boolean reachesCopper(int footprint)
    {
        final double reach = ComponentKind.RELAY.getRadius() - 1.0;
        boolean reaches = false;
        for (int i = 0; i < grid.size() && !reaches; i++)
        {
            final double distance = grid.getFootprint(i).getDistance(grid.getX(footprint), grid.getY(footprint));
            reaches = world.getDeposit(i) > 0 && distance <= reach && !isBesideField(i);
        }
        return reaches;
    }
}
