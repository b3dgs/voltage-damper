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
import com.b3dgs.voltagedamper.board.Source;
import com.b3dgs.voltagedamper.board.Trace;
import com.b3dgs.voltagedamper.roster.ComponentKind;

/**
 * The grid of the player over the footprints of a board. A Transformer of the player joined to a source by a trace is
 * powered, and the power goes on along the traces through every component in place, the player's or the device's. The
 * powered components of the player give a field, a disc around them where its units obey: no power, no control.
 * 
 * <p>The fuses split the grid into sections: the components that the traces join without going through a fuse. A
 * section that trips carries no power until it is armed again, and what it fed then starts in stages. A footprint
 * is known by its rank on the board, a section by the lowest rank of its components. The state changes only in
 * {@link #place(int, ComponentKind)}, {@link #remove(int)}, {@link #trip(int)}, {@link #arm(boolean[])} and {@link
 * #start(int)}.
 */
public final class PowerGrid
{
    /** No footprint. */
    public static final int NONE = -1;
    /** The name of the component on an empty footprint. */
    public static final String EMPTY = "";
    /** The end of a trace that is on a source. */
    private static final int SOURCE = -2;
    /** How far the end of a trace can be from a source it joins, in cells. */
    private static final double JOINED = 0.1;

    /** The footprints. */
    private final List<Footprint> footprints;
    /** The footprint at the first end of each trace, or {@link #NONE} or {@link #SOURCE}. */
    private final int[] starts;
    /** The footprint at the last end of each trace, or {@link #NONE} or {@link #SOURCE}. */
    private final int[] ends;
    /** The name of the component on each footprint, {@link #EMPTY} for none. */
    private final String[] parts;
    /** The component of the player on each footprint, <code>null</code> for none. */
    private final ComponentKind[] kinds;
    /** What is joined to a source. */
    private final boolean[] sourced;
    /** What the power reaches. */
    private final boolean[] fed;
    /** What is powered: what the power reaches, once it is started. */
    private final boolean[] powered;
    /** What tripped and is not armed again yet. */
    private final boolean[] tripped;
    /** What the power reaches again and is not started yet. */
    private final boolean[] waiting;
    /** The section of each component, {@link #NONE} for a fuse and an empty footprint. */
    private final int[] sections;
    /** The lowest rank of what the power joins to each component, fuses included, {@link #NONE} without power. */
    private final int[] circuits;
    /** The number of changes since the start. */
    private int changes;

    /**
     * Create the grid of a board with the components in place at the start.
     * 
     * @param board The board.
     * @throws IllegalArgumentException If a component of the player is not one it builds.
     */
    public PowerGrid(Board board)
    {
        super();
        footprints = board.footprints();
        parts = new String[footprints.size()];
        Arrays.fill(parts, EMPTY);
        kinds = new ComponentKind[parts.length];
        sourced = new boolean[parts.length];
        fed = new boolean[parts.length];
        powered = new boolean[parts.length];
        tripped = new boolean[parts.length];
        waiting = new boolean[parts.length];
        sections = new int[parts.length];
        circuits = new int[parts.length];
        for (final Placement placement : board.placements())
        {
            final int footprint = footprints.indexOf(placement.footprint());
            parts[footprint] = placement.part();
            kinds[footprint] = placement.owned() ? ComponentKind.of(placement.part()) : null;
        }
        final List<Trace> traces = board.traces();
        starts = new int[traces.size()];
        ends = new int[traces.size()];
        for (int i = 0; i < starts.length; i++)
        {
            final Trace trace = traces.get(i);
            final double length = trace.getLength();
            starts[i] = findEnd(board.sources(), trace.getX(0.0), trace.getY(0.0));
            ends[i] = findEnd(board.sources(), trace.getX(length), trace.getY(length));
            join(starts[i], ends[i]);
            join(ends[i], starts[i]);
        }
        compute();
    }

    /**
     * Put a component of the player on an empty footprint.
     * 
     * @param footprint The footprint.
     * @param kind The component.
     * @throws IllegalArgumentException If the footprint is taken, or not of the size of the component.
     */
    public void place(int footprint, ComponentKind kind)
    {
        if (!isEmpty(footprint) || kind.getSize() != footprints.get(footprint).size())
        {
            throw new IllegalArgumentException("No place for " + kind + " on " + footprints.get(footprint));
        }
        parts[footprint] = kind.getPart();
        kinds[footprint] = kind;
        compute();
    }

    /**
     * Take a component of the player away from its footprint.
     * 
     * @param footprint The footprint.
     * @throws IllegalArgumentException If the player has no component there.
     */
    public void remove(int footprint)
    {
        if (kinds[footprint] == null)
        {
            throw new IllegalArgumentException("Nothing of the player on " + footprints.get(footprint));
        }
        parts[footprint] = EMPTY;
        kinds[footprint] = null;
        tripped[footprint] = false;
        compute();
    }

    /**
     * Cut the power of a section, until it is armed again.
     * 
     * @param section The section.
     */
    public void trip(int section)
    {
        for (int i = 0; i < sections.length; i++)
        {
            tripped[i] |= sections[i] == section;
        }
        compute();
    }

    /**
     * Arm again what tripped. The power goes through it at once. The Transformers give theirs at once too, and the
     * components of the player that draw current and that the power reaches again wait for {@link #start(int)}.
     * 
     * @param ready The footprints to arm.
     */
    public void arm(boolean[] ready)
    {
        final boolean[] before = fed.clone();
        for (int i = 0; i < tripped.length; i++)
        {
            tripped[i] &= !ready[i];
        }
        spread();
        for (int i = 0; i < waiting.length; i++)
        {
            waiting[i] |= fed[i] && !before[i] && kinds[i] != null && kinds[i].getDraw() > 0;
        }
        compute();
    }

    /**
     * Start a component that waits for it.
     * 
     * @param footprint Its footprint.
     */
    public void start(int footprint)
    {
        waiting[footprint] = false;
        compute();
    }

    /**
     * Check if a place is in the field of a powered component, its edge included.
     * 
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @return <code>true</code> if the units of the player obey there.
     */
    public boolean isInField(double x, double y)
    {
        return findFeeder(x, y) != NONE;
    }

    /**
     * Find the component whose field feeds a place: the nearest one, when several fields cover it.
     * 
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @return The footprint of the component, {@link #NONE} out of every field.
     */
    public int findFeeder(double x, double y)
    {
        int found = NONE;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < powered.length; i++)
        {
            final double radius = getRadius(i);
            final double dx = x - getX(i);
            final double dy = y - getY(i);
            final double distance = dx * dx + dy * dy;
            if (radius > 0.0 && distance <= radius * radius && distance < best)
            {
                best = distance;
                found = i;
            }
        }
        return found;
    }

    /**
     * Find the footprint at a place, the one whose center is the nearest when several are within the margin.
     * 
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @param margin How far around it a footprint is still found, in cells.
     * @return The footprint, {@link #NONE} if none.
     */
    public int find(double x, double y, double margin)
    {
        int found = NONE;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < powered.length; i++)
        {
            final double dx = x - getX(i);
            final double dy = y - getY(i);
            final double distance = dx * dx + dy * dy;
            if (distance < best && footprints.get(i).contains(x, y, margin))
            {
                best = distance;
                found = i;
            }
        }
        return found;
    }

    /**
     * Get the number of footprints.
     * 
     * @return The count.
     */
    public int size()
    {
        return powered.length;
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
     * @return The name, {@link #EMPTY} if none.
     */
    public String getPart(int footprint)
    {
        return parts[footprint];
    }

    /**
     * Get the component of the player on a footprint.
     * 
     * @param footprint The footprint.
     * @return The component, <code>null</code> if the footprint is empty or holds a part of the device.
     */
    public ComponentKind getKind(int footprint)
    {
        return kinds[footprint];
    }

    /**
     * Check if a component is powered.
     * 
     * @param footprint Its footprint.
     * @return <code>true</code> if it is.
     */
    public boolean isPowered(int footprint)
    {
        return powered[footprint];
    }

    /**
     * Check if a component tripped and is not armed again yet.
     * 
     * @param footprint Its footprint.
     * @return <code>true</code> if it did.
     */
    public boolean isTripped(int footprint)
    {
        return tripped[footprint];
    }

    /**
     * Check if the power reaches a component again, which is not started yet.
     * 
     * @param footprint Its footprint.
     * @return <code>true</code> if it waits for its start.
     */
    public boolean isWaiting(int footprint)
    {
        return waiting[footprint];
    }

    /**
     * Get the section a component is in.
     * 
     * @param footprint Its footprint.
     * @return The lowest rank of the components of the section, {@link #NONE} for a fuse or an empty footprint.
     */
    public int getSection(int footprint)
    {
        return sections[footprint];
    }

    /**
     * Get the circuit a component is in: all that the power joins, through the fuses too.
     * 
     * @param footprint Its footprint.
     * @return The lowest rank of what is in the circuit, {@link #NONE} without power.
     */
    public int getCircuit(int footprint)
    {
        return circuits[footprint];
    }

    /**
     * Check if a footprint holds a fuse, the player's or the device's.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if it does.
     */
    public boolean isFuse(int footprint)
    {
        return ComponentKind.FUSE.getPart().equals(parts[footprint]);
    }

    /**
     * Check if a fuse is of use: it joins two sections, which no other way joins.
     * 
     * @param footprint Its footprint.
     * @return <code>true</code> if it splits the grid there.
     */
    public boolean isSplitting(int footprint)
    {
        int first = NONE;
        boolean splits = false;
        for (int i = 0; i < starts.length && !splits; i++)
        {
            final int other = getOther(i, footprint);
            final int section = other >= 0 ? sections[other] : NONE;
            splits = section != NONE && first != NONE && section != first;
            first = section == NONE ? first : section;
        }
        return isFuse(footprint) && splits;
    }

    /**
     * Check if a section next to a fuse that splits the grid tripped.
     * 
     * @param footprint Its footprint.
     * @return <code>true</code> if the fuse is blown.
     */
    public boolean isBlown(int footprint)
    {
        boolean blown = false;
        for (int i = 0; i < starts.length && !blown; i++)
        {
            final int other = getOther(i, footprint);
            blown = other >= 0 && tripped[other];
        }
        return blown && isSplitting(footprint);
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
     * Check if a trace joins a footprint to a powered component: what stands there is powered too.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if one does.
     */
    public boolean isLinked(int footprint)
    {
        boolean linked = false;
        for (int i = 0; i < starts.length && !linked; i++)
        {
            linked = starts[i] == footprint && isOn(ends[i]) || ends[i] == footprint && isOn(starts[i]);
        }
        return linked;
    }

    /**
     * Check if the current runs in a trace: both its ends are powered, or one is and the other is a source.
     * 
     * @param trace The rank of the trace on the board.
     * @return <code>true</code> if it does.
     */
    public boolean isLive(int trace)
    {
        final int start = starts[trace];
        final int end = ends[trace];
        return isLive(start, end) || isLive(end, start);
    }

    /**
     * Get the radius of the field a component gives now.
     * 
     * @param footprint Its footprint.
     * @return The radius in cells, 0 if it gives none.
     */
    public double getRadius(int footprint)
    {
        return powered[footprint] && kinds[footprint] != null ? kinds[footprint].getRadius() : 0.0;
    }

    /**
     * Get the center of a footprint, horizontally.
     * 
     * @param footprint The footprint.
     * @return The place in cells.
     */
    public double getX(int footprint)
    {
        return footprints.get(footprint).getCenterX();
    }

    /**
     * Get the center of a footprint, vertically.
     * 
     * @param footprint The footprint.
     * @return The place in cells.
     */
    public double getY(int footprint)
    {
        return footprints.get(footprint).getCenterY();
    }

    /**
     * Get the number of times the grid changed: what is drawn from its fields is the same while this is.
     * 
     * @return The count, 1 at the start.
     */
    public int getChanges()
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

    /**
     * Get what is at the other end of a trace.
     * 
     * @param trace The rank of the trace.
     * @param footprint The footprint at one end.
     * @return The other end, {@link #NONE} if the trace does not join this footprint.
     */
    private int getOther(int trace, int footprint)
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
     * Find what the power reaches, what is powered there, and the sections.
     */
    private void compute()
    {
        spread();
        for (int i = 0; i < powered.length; i++)
        {
            waiting[i] &= fed[i];
            powered[i] = fed[i] && !waiting[i];
            sections[i] = isEmpty(i) || isFuse(i) ? NONE : i;
            circuits[i] = fed[i] ? i : NONE;
        }
        gather(sections);
        gather(circuits);
        changes++;
    }

    /**
     * Give to all that the traces join the same number, the lowest one.
     * 
     * @param groups The number of each footprint, {@link #NONE} for what joins nothing.
     */
    private void gather(int[] groups)
    {
        boolean gathers = true;
        while (gathers)
        {
            gathers = false;
            for (int i = 0; i < starts.length; i++)
            {
                final int start = starts[i] >= 0 ? groups[starts[i]] : NONE;
                final int end = ends[i] >= 0 ? groups[ends[i]] : NONE;
                if (start != end && start != NONE && end != NONE)
                {
                    final int lowest = Math.min(start, end);
                    groups[starts[i]] = lowest;
                    groups[ends[i]] = lowest;
                    gathers = true;
                }
            }
        }
    }

    /**
     * Find what the power reaches: the Transformers of the player on a source, then all they reach along the traces,
     * but what tripped.
     */
    private void spread()
    {
        for (int i = 0; i < fed.length; i++)
        {
            fed[i] = sourced[i] && kinds[i] == ComponentKind.TRANSFORMER && !tripped[i];
        }
        boolean spreads = true;
        while (spreads)
        {
            spreads = false;
            for (int i = 0; i < starts.length; i++)
            {
                if (spread(starts[i], ends[i]) || spread(ends[i], starts[i]))
                {
                    spreads = true;
                }
            }
        }
    }

    /**
     * Power a component from the other end of a trace.
     * 
     * @param from The end the power comes from.
     * @param to The end it goes to.
     * @return <code>true</code> if the component was not powered and is now.
     */
    private boolean spread(int from, int to)
    {
        final boolean spreads = isOn(from) && to >= 0 && !fed[to] && carries(to);
        if (spreads)
        {
            fed[to] = true;
        }
        return spreads;
    }

    /**
     * Check if the power can go through a footprint: it holds a component that is not tripped.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if it can.
     */
    private boolean carries(int footprint)
    {
        return !isEmpty(footprint) && !tripped[footprint];
    }

    /**
     * Check if the end of a trace is a component the power reaches.
     * 
     * @param end A footprint, a source or nothing.
     * @return <code>true</code> if it is.
     */
    private boolean isOn(int end)
    {
        return end >= 0 && fed[end];
    }

    /**
     * Check if the current runs from an end of a trace to the other.
     * 
     * @param from A footprint or a source.
     * @param to The other end.
     * @return <code>true</code> if it does.
     */
    private boolean isLive(int from, int to)
    {
        return isOn(to) && (from == SOURCE || isOn(from));
    }
}
