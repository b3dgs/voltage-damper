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

import java.util.Arrays;

import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.roster.Weapon;

/**
 * The last arcs of the fights and the last bursts of what was lost, for those who draw them and play
 * their sounds. They change nothing in the
 * match. When there are too many, a new one takes the place of the oldest.
 */
public final class Effects
{
    /** The time an arc shows, in seconds. */
    public static final double ARC_TIME = 0.18;
    /** The time a burst shows, in seconds. */
    public static final double BURST_TIME = 0.7;
    /** The most effects at once. */
    public static final int CAPACITY = 128;
    /** The values of a place: its start then its end, each one horizontally then vertically. */
    private static final int VALUES = 4;

    /** The places of each effect, in cells. */
    private final double[] places = new double[CAPACITY * VALUES];
    /** The size of each burst, in cells, 0 for an arc. */
    private final double[] sizes = new double[CAPACITY];
    /** What is left of the time of each effect, in seconds. */
    private final double[] times = new double[CAPACITY];
    /** The player who made each arc, or who lost what bursts. */
    private final Side[] sides = new Side[CAPACITY];
    /** What made each arc, <code>null</code> for a burst. */
    private final Weapon[] weapons = new Weapon[CAPACITY];
    /** The effects since the start of the match. */
    private long count;

    /**
     * Get the rank of an effect by its order since the start of the match.
     * 
     * @param order Its order, from 0, one of the last {@link #CAPACITY} ones.
     * @return Its rank.
     */
    public static int getRank(long order)
    {
        return (int) (order % CAPACITY);
    }

    /**
     * Create the effects, none yet.
     */
    Effects()
    {
        super();
        Arrays.fill(sides, Side.PLAYER);
    }

    /**
     * Advance by one fixed step.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    void update(double stepSeconds)
    {
        for (int i = 0; i < CAPACITY; i++)
        {
            times[i] = Math.max(0.0, times[i] - stepSeconds);
        }
    }

    /**
     * Show an arc.
     * 
     * @param side The player who makes it.
     * @param weapon What makes it.
     * @param fromX Its start, horizontally, in cells.
     * @param fromY Its start, vertically, in cells.
     * @param toX Its end, horizontally, in cells.
     * @param toY Its end, vertically, in cells.
     */
    void arc(Side side, Weapon weapon, double fromX, double fromY, double toX, double toY)
    {
        final int effect = add(side, weapon, ARC_TIME, 0.0);
        place(effect, fromX, fromY, toX, toY);
    }

    /**
     * Show a burst.
     * 
     * @param side The player who loses something.
     * @param x Its center, horizontally, in cells.
     * @param y Its center, vertically, in cells.
     * @param size Its size, in cells.
     */
    void burst(Side side, double x, double y, double size)
    {
        final int effect = add(side, null, BURST_TIME, size);
        place(effect, x, y, x, y);
    }

    /**
     * Add an effect, without its places.
     * 
     * @param side The player.
     * @param weapon What makes it, <code>null</code> for a burst.
     * @param time The time it shows, in seconds.
     * @param size Its size, in cells.
     * @return Its rank.
     */
    private int add(Side side, Weapon weapon, double time, double size)
    {
        final int next = getRank(count);
        count++;
        weapons[next] = weapon;
        sides[next] = side;
        times[next] = time;
        sizes[next] = size;
        return next;
    }

    /**
     * Set the places of an effect.
     * 
     * @param effect Its rank.
     * @param fromX Its start, horizontally, in cells.
     * @param fromY Its start, vertically, in cells.
     * @param toX Its end, horizontally, in cells.
     * @param toY Its end, vertically, in cells.
     */
    private void place(int effect, double fromX, double fromY, double toX, double toY)
    {
        final int first = effect * VALUES;
        places[first] = fromX;
        places[first + 1] = fromY;
        places[first + 2] = toX;
        places[first + VALUES - 1] = toY;
    }

    /**
     * Get the number of effects since the start of the match.
     * 
     * @return The count.
     */
    public long getCount()
    {
        return count;
    }

    /**
     * Get what made an arc.
     * 
     * @param effect Its rank.
     * @return What it is, <code>null</code> for a burst.
     */
    public Weapon getWeapon(int effect)
    {
        return weapons[effect];
    }

    /**
     * Get how much of an effect still shows.
     * 
     * @param effect Its rank, below {@link #CAPACITY}.
     * @return The share of its time left, from 1 to 0 for none.
     */
    public double getLeft(int effect)
    {
        return times[effect] / (isBurst(effect) ? BURST_TIME : ARC_TIME);
    }

    /**
     * Check if an effect is a burst.
     * 
     * @param effect Its rank.
     * @return <code>true</code> for a burst, <code>false</code> for an arc.
     */
    public boolean isBurst(int effect)
    {
        return sizes[effect] > 0.0;
    }

    /**
     * Get the size of a burst.
     * 
     * @param effect Its rank.
     * @return The size in cells.
     */
    public double getSize(int effect)
    {
        return sizes[effect];
    }

    /**
     * Get the player who made an arc, or who lost what bursts.
     * 
     * @param effect Its rank.
     * @return The player.
     */
    public Side getSide(int effect)
    {
        return sides[effect];
    }

    /**
     * Get the start of an effect, horizontally.
     * 
     * @param effect Its rank.
     * @return The place in cells.
     */
    public double getFromX(int effect)
    {
        return places[effect * VALUES];
    }

    /**
     * Get the start of an effect, vertically.
     * 
     * @param effect Its rank.
     * @return The place in cells.
     */
    public double getFromY(int effect)
    {
        return places[effect * VALUES + 1];
    }

    /**
     * Get the end of an arc, horizontally.
     * 
     * @param effect Its rank.
     * @return The place in cells.
     */
    public double getToX(int effect)
    {
        return places[effect * VALUES + 2];
    }

    /**
     * Get the end of an arc, vertically.
     * 
     * @param effect Its rank.
     * @return The place in cells.
     */
    public double getToY(int effect)
    {
        return places[effect * VALUES + VALUES - 1];
    }
}
