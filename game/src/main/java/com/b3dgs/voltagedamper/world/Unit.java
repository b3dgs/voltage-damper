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

import com.b3dgs.lionengine.pathfinding.GridPath;
import com.b3dgs.voltagedamper.roster.UnitKind;

/**
 * A unit: its place, the path of its order, the footprint it works on and its charge. In a field of power it obeys and
 * charges. Out of every field it still belongs to its player: it ends its order, then holds on its charge, then goes
 * dormant where it is until a field covers it again.
 */
public final class Unit
{
    /** Speed, in cells per second. */
    public static final double SPEED = 5.0;
    /** Time a full charge lasts out of every field, in seconds. */
    public static final double FULL_CHARGE = 20.0;
    /** Seconds of charge won by each second in a field. */
    public static final double REFILL = 4.0;
    /** No footprint to work on. */
    public static final int NONE = -1;
    /** The center of a cell. */
    private static final double CENTER = Router.CENTER;

    /** What the unit is. */
    private final UnitKind kind;
    /** The path of the order, its first cell the one the unit was in. */
    private final GridPath path;
    /** The cell of the path the unit goes to. */
    private int next;
    /** The horizontal place, in cells. */
    private double x;
    /** The vertical place, in cells. */
    private double y;
    /** The horizontal part of the way the unit faces, of length 1 with the vertical one. */
    private double facingX = 1.0;
    /** The vertical part of the way the unit faces. */
    private double facingY;
    /** What is left of the charge, in seconds. */
    private double charge = FULL_CHARGE;
    /** <code>true</code> in a field of power. */
    private boolean controlled;
    /** The footprint the unit works on, or goes to for it. */
    private int target = NONE;
    /** <code>true</code> if the unit worked in the last step. */
    private boolean working;
    /** The time worked since the last copper came, in seconds. */
    private double beat;

    /**
     * Create the unit at the center of its first cell, fully charged.
     * 
     * @param kind What the unit is.
     * @param cellX Its cell, horizontally.
     * @param cellY Its cell, vertically.
     * @param cells The number of cells of the board.
     * @param controlled <code>true</code> if it starts in a field of power.
     */
    Unit(UnitKind kind, int cellX, int cellY, int cells, boolean controlled)
    {
        super();
        this.kind = kind;
        path = new GridPath(cells);
        x = cellX + CENTER;
        y = cellY + CENTER;
        this.controlled = controlled;
    }

    /**
     * Get the path of the order, to write a new one in it before {@link #follow()}.
     * 
     * @return The path.
     */
    GridPath getPath()
    {
        return path;
    }

    /**
     * Follow the path that was written, or go back to the center of its cell when the path has no other.
     */
    void follow()
    {
        next = path.getLength() > 1 ? 1 : 0;
    }

    /**
     * Advance the charge by one fixed step, and wake or go dormant with it.
     * 
     * @param inField <code>true</code> in a field of power.
     * @param stepSeconds The duration of the step, in seconds.
     */
    void charge(boolean inField, double stepSeconds)
    {
        controlled = inField;
        if (inField)
        {
            charge = Math.min(FULL_CHARGE, charge + REFILL * stepSeconds);
        }
        else
        {
            charge = Math.max(0.0, charge - stepSeconds);
            if (isDormant())
            {
                path.clear();
                next = 0;
            }
        }
    }

    /**
     * Advance along the path by one fixed step.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    void move(double stepSeconds)
    {
        double left = SPEED * stepSeconds;
        while (left > 0.0 && isMoving())
        {
            final double dx = path.getX(next) + CENTER - x;
            final double dy = path.getY(next) + CENTER - y;
            final double distance = Math.sqrt(dx * dx + dy * dy);
            if (distance > 0.0)
            {
                facingX = dx / distance;
                facingY = dy / distance;
            }
            if (distance > left)
            {
                x += facingX * left;
                y += facingY * left;
            }
            else
            {
                x = path.getX(next) + CENTER;
                y = path.getY(next) + CENTER;
                next++;
            }
            left -= distance;
        }
    }

    /**
     * Give the unit a footprint to work on.
     * 
     * @param footprint The footprint, {@link #NONE} for none.
     */
    void setTarget(int footprint)
    {
        target = footprint;
        beat = 0.0;
    }

    /**
     * Tell if the unit works in this step.
     * 
     * @param working <code>true</code> if it does.
     */
    void setWorking(boolean working)
    {
        this.working = working;
    }

    /**
     * Count the time worked, and check if it is the one of a beat, which starts again then.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     * @param period The time of a beat, in seconds.
     * @return <code>true</code> at the end of a beat.
     */
    boolean beat(double stepSeconds, double period)
    {
        beat += stepSeconds;
        final boolean ended = beat >= period;
        if (ended)
        {
            beat -= period;
        }
        return ended;
    }

    /**
     * Turn the unit to a place.
     * 
     * @param placeX The place, horizontally, in cells.
     * @param placeY The place, vertically, in cells.
     */
    void face(double placeX, double placeY)
    {
        final double dx = placeX - x;
        final double dy = placeY - y;
        final double distance = Math.sqrt(dx * dx + dy * dy);
        if (distance > 0.0)
        {
            facingX = dx / distance;
            facingY = dy / distance;
        }
    }

    /**
     * Get the footprint the unit works on, or goes to for it.
     * 
     * @return The rank of the footprint, {@link #NONE} if none.
     */
    public int getTarget()
    {
        return target;
    }

    /**
     * Check if the unit worked in the last step.
     * 
     * @return <code>true</code> if it did.
     */
    public boolean isWorking()
    {
        return working;
    }

    /**
     * Get what the unit is.
     * 
     * @return The unit.
     */
    public UnitKind getKind()
    {
        return kind;
    }

    /**
     * Get the horizontal place.
     * 
     * @return The place in cells.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Get the vertical place.
     * 
     * @return The place in cells.
     */
    public double getY()
    {
        return y;
    }

    /**
     * Get the horizontal part of the way the unit faces.
     * 
     * @return The part, from -1 to 1.
     */
    public double getFacingX()
    {
        return facingX;
    }

    /**
     * Get the vertical part of the way the unit faces.
     * 
     * @return The part, from -1 to 1.
     */
    public double getFacingY()
    {
        return facingY;
    }

    /**
     * Get what is left of the charge.
     * 
     * @return The share, from 0 to 1.
     */
    public double getCharge()
    {
        return charge / FULL_CHARGE;
    }

    /**
     * Check if the unit is in a field of power, where it obeys.
     * 
     * @return <code>true</code> if it is.
     */
    public boolean isControlled()
    {
        return controlled;
    }

    /**
     * Check if the unit is dormant: out of every field, its charge spent.
     * 
     * @return <code>true</code> if it is.
     */
    public boolean isDormant()
    {
        return !controlled && charge <= 0.0;
    }

    /**
     * Check if the unit has an order to end.
     * 
     * @return <code>true</code> if it has.
     */
    public boolean isMoving()
    {
        return next < path.getLength();
    }

    /**
     * Get the first cell of the path the unit has still to reach.
     * 
     * @return The rank in the path, {@link #getPathLength()} when it reached them all.
     */
    public int getPathNext()
    {
        return next;
    }

    /**
     * Get the number of cells of the path.
     * 
     * @return The count, 0 without an order.
     */
    public int getPathLength()
    {
        return path.getLength();
    }

    /**
     * Get the center of a cell of the path, horizontally.
     * 
     * @param rank The rank in the path.
     * @return The place in cells.
     */
    public double getPathX(int rank)
    {
        return path.getX(rank) + CENTER;
    }

    /**
     * Get the center of a cell of the path, vertically.
     * 
     * @param rank The rank in the path.
     * @return The place in cells.
     */
    public double getPathY(int rank)
    {
        return path.getY(rank) + CENTER;
    }
}
