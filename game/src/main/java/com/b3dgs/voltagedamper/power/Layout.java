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
package com.b3dgs.voltagedamper.power;

import java.util.Arrays;
import java.util.List;

import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.Placement;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.board.Source;
import com.b3dgs.voltagedamper.board.Trace;
import com.b3dgs.voltagedamper.roster.ComponentKind;

/**
 * What stands on the footprints of a board, whose it is, and what the traces join: the same for both players, each of
 * them with its {@link PowerGrid} over it. A footprint is known by its rank on the board.
 */
public final class Layout
{
    /** No footprint. */
    static final int NONE = -1;
    /** The end of a trace that is on a source. */
    static final int SOURCE = -2;
    /** The name of the component on an empty footprint. */
    private static final String EMPTY = "";
    /** What is between the two parts of an error. */
    private static final String ON = " on ";
    /** How far the end of a trace can be from a source it joins, in cells. */
    private static final double JOINED = 0.1;

    /** The footprints. */
    private final List<Footprint> footprints;
    /** The footprint at the first end of each trace, or {@link #NONE} or {@link #SOURCE}. */
    private final int[] starts;
    /** The footprint at the last end of each trace, or {@link #NONE} or {@link #SOURCE}. */
    private final int[] ends;
    /** The length of each trace, in cells. */
    private final double[] lengths;
    /** The name of the component on each footprint, {@link #EMPTY} for none. */
    private final String[] parts;
    /** The component of a player on each footprint, <code>null</code> for none. */
    private final ComponentKind[] kinds;
    /** The player whose component is on each footprint, <code>null</code> for none. */
    private final Side[] sides;
    /** What is joined to a source. */
    private final boolean[] sourced;
    /** The number of changes since the start. */
    private int changes;

    /**
     * Create the layout of a board with the components in place at the start.
     * 
     * @param board The board.
     * @throws IllegalArgumentException If a component of a player is not one it builds.
     */
    public Layout(Board board)
    {
        super();
        footprints = board.footprints();
        parts = new String[footprints.size()];
        Arrays.fill(parts, EMPTY);
        kinds = new ComponentKind[parts.length];
        sides = new Side[parts.length];
        sourced = new boolean[parts.length];
        for (final Placement placement : board.placements())
        {
            final int footprint = footprints.indexOf(placement.footprint());
            parts[footprint] = placement.part();
            sides[footprint] = placement.side();
            kinds[footprint] = placement.side() == null ? null : ComponentKind.of(placement.part());
        }
        final List<Trace> traces = board.traces();
        starts = new int[traces.size()];
        ends = new int[traces.size()];
        lengths = new double[traces.size()];
        for (int i = 0; i < starts.length; i++)
        {
            final Trace trace = traces.get(i);
            final double length = trace.getLength();
            starts[i] = findEnd(board.sources(), trace.getX(0.0), trace.getY(0.0));
            ends[i] = findEnd(board.sources(), trace.getX(length), trace.getY(length));
            lengths[i] = length;
            join(starts[i], ends[i]);
            join(ends[i], starts[i]);
        }
    }

    /**
     * Put a component of a player on an empty footprint.
     * 
     * @param footprint The footprint.
     * @param side The player.
     * @param kind The component.
     * @throws IllegalArgumentException If the footprint is taken, or not of the size of the component.
     */
    void place(int footprint, Side side, ComponentKind kind)
    {
        if (!isEmpty(footprint) || kind.getSize() != footprints.get(footprint).size())
        {
            throw new IllegalArgumentException("No place for " + kind + ON + footprints.get(footprint));
        }
        parts[footprint] = kind.getPart();
        kinds[footprint] = kind;
        sides[footprint] = side;
        changes++;
    }

    /**
     * Take a component of a player away from its footprint.
     * 
     * @param footprint The footprint.
     * @param side The player.
     * @throws IllegalArgumentException If the player has no component there.
     */
    void remove(int footprint, Side side)
    {
        if (sides[footprint] != side)
        {
            throw new IllegalArgumentException("Nothing of " + side + ON + footprints.get(footprint));
        }
        parts[footprint] = EMPTY;
        kinds[footprint] = null;
        sides[footprint] = null;
        changes++;
    }

    /**
     * Get the number of footprints.
     * 
     * @return The count.
     */
    public int size()
    {
        return parts.length;
    }

    /**
     * Get a footprint.
     * 
     * @param footprint Its rank.
     * @return The footprint.
     */
    public Footprint getFootprint(int footprint)
    {
        return footprints.get(footprint);
    }

    /**
     * Check if a footprint has no component.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if it has none.
     */
    public boolean isEmpty(int footprint)
    {
        return parts[footprint].isEmpty();
    }

    /**
     * Get the name of the component on a footprint.
     * 
     * @param footprint The footprint.
     * @return The name, empty if none.
     */
    public String getPart(int footprint)
    {
        return parts[footprint];
    }

    /**
     * Get the component of a player on a footprint.
     * 
     * @param footprint The footprint.
     * @return The component, <code>null</code> if the footprint is empty or holds a part of the device.
     */
    public ComponentKind getKind(int footprint)
    {
        return kinds[footprint];
    }

    /**
     * Get the player whose component is on a footprint.
     * 
     * @param footprint The footprint.
     * @return The player, <code>null</code> if the footprint is empty or holds a part of the device.
     */
    public Side getSide(int footprint)
    {
        return sides[footprint];
    }

    /**
     * Check if a trace joins a footprint to a source, which a Transformer diverts there.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if one does.
     */
    public boolean isSourced(int footprint)
    {
        return sourced[footprint];
    }

    /**
     * Get the number of traces.
     * 
     * @return The count.
     */
    int getTraceCount()
    {
        return starts.length;
    }

    /**
     * Get what is at the first end of a trace.
     * 
     * @param trace The rank of the trace.
     * @return The footprint, {@link #SOURCE} or {@link #NONE}.
     */
    int getStart(int trace)
    {
        return starts[trace];
    }

    /**
     * Get what is at the last end of a trace.
     * 
     * @param trace The rank of the trace.
     * @return The footprint, {@link #SOURCE} or {@link #NONE}.
     */
    int getEnd(int trace)
    {
        return ends[trace];
    }

    /**
     * Get the length of a trace.
     * 
     * @param trace The rank of the trace.
     * @return The length in cells.
     */
    double getLength(int trace)
    {
        return lengths[trace];
    }

    /**
     * Get what is at the other end of a trace.
     * 
     * @param trace The rank of the trace.
     * @param footprint The footprint at one end.
     * @return The other end, {@link #NONE} if the trace does not join this footprint.
     */
    int getOther(int trace, int footprint)
    {
        int other = NONE;
        if (starts[trace] == footprint)
        {
            other = ends[trace];
        }
        else if (ends[trace] == footprint)
        {
            other = starts[trace];
        }
        return other;
    }

    /**
     * Get the number of components put or taken away since the start.
     * 
     * @return The count.
     */
    int getChanges()
    {
        return changes;
    }

    /**
     * Find what is at an end of a trace.
     * 
     * @param sources The sources of the board.
     * @param x The end, horizontally, in cells.
     * @param y The end, vertically, in cells.
     * @return The footprint, {@link #SOURCE} or {@link #NONE}.
     */
    private int findEnd(List<Source> sources, double x, double y)
    {
        int found = NONE;
        for (final Source source : sources)
        {
            if (Math.abs(source.x() - x) <= JOINED && Math.abs(source.y() - y) <= JOINED)
            {
                found = SOURCE;
            }
        }
        for (int i = 0; i < parts.length && found == NONE; i++)
        {
            if (footprints.get(i).contains(x, y, 0.0))
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Note a footprint joined to a source.
     * 
     * @param source An end of a trace.
     * @param footprint The other end.
     */
    private void join(int source, int footprint)
    {
        if (source == SOURCE && footprint >= 0)
        {
            sourced[footprint] = true;
        }
    }
}
