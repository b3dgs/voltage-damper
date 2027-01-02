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

import java.util.List;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.Buildable;
import com.b3dgs.voltagedamper.world.Colony;
import com.b3dgs.voltagedamper.world.Workshop;
import com.b3dgs.voltagedamper.world.World;

/**
 * The ring of what the player can order on a footprint, at the same size on the frame whatever the zoom: wide enough
 * for a finger, moved with the footprint and kept inside the frame. The controls change it, its painter reads it.
 */
public final class Ring
{
    /** Distance from the center of the ring to the one of a choice, in reference pixels, when they are few. */
    public static final double RADIUS = 88.0;
    /** The same distance with more choices. */
    public static final double WIDE_RADIUS = 132.0;
    /** The most choices of the small ring. */
    private static final int FEW = 4;
    /** Radius of a choice, in reference pixels. */
    public static final double DISC = 38.0;
    /** Space kept between the ring and the edges of the frame, in reference pixels: what the counters take. */
    private static final double EDGE = 56.0;
    /** A whole turn, in degrees. */
    private static final double TURN = 360.0;
    /** A quarter turn, in degrees. */
    private static final double QUARTER = 90.0;

    /** What can be ordered, none while the ring is closed. */
    private List<Buildable> choices = List.of();
    /** The footprint. */
    private int footprint = PowerGrid.NONE;
    /** The changes of the grid the choices were read at. */
    private int changes;
    /** What the footprint had to make when the choices were read. */
    private int orders;
    /** The rank of the choice the gamepad takes. */
    private int current;
    /** The center on the frame, horizontally, in pixels. */
    private double centerX;
    /** The center on the frame, vertically, in pixels. */
    private double centerY;
    /** Pixels of the frame per reference pixel. */
    private double unit = 1.0;

    /**
     * Create the ring, closed.
     */
    public Ring()
    {
        super();
    }

    /**
     * Open the ring on a footprint, or close it if there is nothing to order there.
     * 
     * @param world The match.
     * @param opened The footprint.
     * @return <code>true</code> if it is open.
     */
    public boolean open(World world, int opened)
    {
        footprint = opened;
        final Colony player = world.getColony(Side.PLAYER);
        choices = player.getChoices(opened);
        changes = player.getGrid().getChanges();
        orders = countOrders(player, opened);
        current = 0;
        if (choices.isEmpty())
        {
            close();
        }
        return isOpen();
    }

    /**
     * Close the ring.
     */
    public void close()
    {
        choices = List.of();
        footprint = PowerGrid.NONE;
    }

    /**
     * Follow the footprint under the view, with what can be ordered there now.
     * 
     * @param world The match.
     * @param view The view.
     */
    public void update(World world, BoardView view)
    {
        final Colony player = world.getColony(Side.PLAYER);
        final PowerGrid grid = player.getGrid();
        if (isOpen()
            && (world.getSite(footprint) != null
                || changes != grid.getChanges()
                || orders != countOrders(player, footprint)))
        {
            final int kept = current;
            if (open(world, footprint))
            {
                current = Math.min(kept, choices.size() - 1);
            }
        }
        if (isOpen())
        {
            unit = Math.max(1, view.getFrameHeight()) / (double) BoardView.REFERENCE_HEIGHT;
            final double room = (getRadius() + DISC + EDGE) * unit;
            final double scale = view.getPixelsPerCell();
            final double middleX = view.getFrameWidth() / 2.0;
            final double middleY = view.getFrameHeight() / 2.0;
            centerX = middleX + limit((grid.getX(footprint) - view.getCenterX()) * scale, middleX - room);
            centerY = middleY + limit((view.getCenterY() - grid.getY(footprint)) * scale, middleY - room);
        }
    }

    /**
     * Find the choice at a point of the frame.
     * 
     * @param frameX The point, horizontally.
     * @param frameY The point, vertically.
     * @return The rank of the choice, {@link PowerGrid#NONE} if none.
     */
    public int find(double frameX, double frameY)
    {
        int found = PowerGrid.NONE;
        for (int i = 0; i < choices.size(); i++)
        {
            final double dx = frameX - getX(i);
            final double dy = frameY - getY(i);
            if (dx * dx + dy * dy <= DISC * unit * DISC * unit)
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Make the choice at a point of the frame the current one, if there is one.
     * 
     * @param frameX The point, horizontally.
     * @param frameY The point, vertically.
     */
    public void hover(double frameX, double frameY)
    {
        final int found = find(frameX, frameY);
        if (found != PowerGrid.NONE)
        {
            current = found;
        }
    }

    /**
     * Make a choice the current one.
     * 
     * @param choice Its rank.
     */
    public void point(int choice)
    {
        current = choice;
    }

    /**
     * Make the choice that lies in a direction the current one.
     * 
     * @param right The direction to the right, or to the left below zero.
     * @param up The direction up, or down below zero.
     */
    public void aim(double right, double up)
    {
        double best = 0.0;
        for (int i = 0; i < choices.size(); i++)
        {
            final double along = right * Angles.cos(getAngle(i)) + up * Angles.sin(getAngle(i));
            if (along > best)
            {
                best = along;
                current = i;
            }
        }
    }

    /**
     * Check if the ring is open.
     * 
     * @return <code>true</code> if it is.
     */
    public boolean isOpen()
    {
        return !choices.isEmpty();
    }

    /**
     * Get the footprint the ring is open on.
     * 
     * @return The footprint, {@link PowerGrid#NONE} if it is closed.
     */
    public int getFootprint()
    {
        return footprint;
    }

    /**
     * Get the number of choices.
     * 
     * @return The count, 0 if the ring is closed.
     */
    public int size()
    {
        return choices.size();
    }

    /**
     * Get a choice.
     * 
     * @param choice Its rank.
     * @return What is ordered.
     */
    public Buildable getChoice(int choice)
    {
        return choices.get(choice);
    }

    /**
     * Get the current choice.
     * 
     * @return Its rank.
     */
    public int getCurrent()
    {
        return current;
    }

    /**
     * Get the center of a choice on the frame, horizontally.
     * 
     * @param choice Its rank.
     * @return The place in pixels.
     */
    public double getX(int choice)
    {
        return centerX + getRadius() * unit * Angles.cos(getAngle(choice));
    }

    /**
     * Get the center of a choice on the frame, vertically.
     * 
     * @param choice Its rank.
     * @return The place in pixels.
     */
    public double getY(int choice)
    {
        return centerY - getRadius() * unit * Angles.sin(getAngle(choice));
    }

    /**
     * Get the center of the ring on the frame, horizontally.
     * 
     * @return The place in pixels.
     */
    public double getCenterX()
    {
        return centerX;
    }

    /**
     * Get the center of the ring on the frame, vertically.
     * 
     * @return The place in pixels.
     */
    public double getCenterY()
    {
        return centerY;
    }

    /**
     * Get the distance from the center of the ring to the one of a choice.
     * 
     * @return The distance in reference pixels.
     */
    public double getRadius()
    {
        return choices.size() > FEW ? WIDE_RADIUS : RADIUS;
    }

    /**
     * Get the size of the interface.
     * 
     * @return The pixels of the frame per reference pixel.
     */
    public double getUnit()
    {
        return unit;
    }

    /**
     * Count what a footprint has to make.
     * 
     * @param player What the player has.
     * @param footprint The footprint.
     * @return The count, 0 if it makes nothing.
     */
    private static int countOrders(Colony player, int footprint)
    {
        final Workshop workshop = player.getWorkshop(footprint);
        return workshop == null ? 0 : workshop.getCount();
    }

    /**
     * Get the direction of a choice: the first one on top when their count is odd, two of them side by side.
     * 
     * @param choice Its rank.
     * @return The angle in degrees.
     */
    private double getAngle(int choice)
    {
        final double step = TURN / choices.size();
        return QUARTER + (choices.size() % 2 == 0 ? step / 2.0 : 0.0) + choice * step;
    }

    /**
     * Keep a distance within a limit, on both sides of zero.
     * 
     * @param distance The distance.
     * @param most The limit, 0 below 0.
     * @return The distance within it.
     */
    private static double limit(double distance, double most)
    {
        final double kept = Math.max(0.0, most);
        return Math.abs(distance) > kept ? Math.copySign(kept, distance) : distance;
    }
}
