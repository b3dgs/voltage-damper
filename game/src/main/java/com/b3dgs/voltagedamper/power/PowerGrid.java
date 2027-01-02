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

import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.roster.ComponentKind;

/**
 * The grid of a player over the footprints of a board. A Transformer of the player joined to a source by a trace is
 * powered, and the power goes on along the traces through every component in place, the player's or the device's, but
 * not the enemy's: each of the two players has its own grid, and the parts of the device carry both. The powered
 * components of the player give a field, a disc around them where its units obey: no power, no control.
 * 
 * <p>The fuses split the grid into sections: the components that the traces join without going through a fuse. A
 * section that trips carries no power until it is armed again, and what it fed then starts in stages. A footprint
 * is known by its rank on the board, a section by the lowest rank of its components. The state changes only in
 * {@link #place(int, ComponentKind)}, {@link #remove(int)}, {@link #trip(int)}, {@link #arm(boolean[])}, {@link
 * #start(int)} and {@link #dampen(boolean[])}.
 * 
 * <p>The voltage falls with the length of trace from the Transformer and where the board is humid. It makes the fields
 * smaller and what the components do slower. A transistor restores it around itself.
 */
public final class PowerGrid
{
    /** No footprint. */
    public static final int NONE = Layout.NONE;
    /** The length of trace from a Transformer along which the voltage is whole, in cells. */
    public static final double WHOLE = 20.0;
    /** The share of the voltage lost along each cell of trace past {@link #WHOLE}. */
    public static final double FALL = 0.01;
    /** The least that a long trace leaves of the voltage. */
    public static final double LEAST = 0.6;
    /** The share of the voltage lost on a humid footprint. */
    public static final double DAMP = 0.25;

    /** What stands on the footprints. */
    private final Layout layout;
    /** The player. */
    private final Side side;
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
    /** The length of trace from the nearest Transformer to each component that the power reaches. */
    private final double[] distances;
    /** What stands where the board is humid. */
    private final boolean[] damps;
    /** The voltage of each component, 1 when it is whole and 0 without power. */
    private final double[] voltages;
    /** The number of changes since the start. */
    private int changes;

    /**
     * Create the grid of a player.
     * 
     * @param layout What stands on the board.
     * @param side The player.
     */
    public PowerGrid(Layout layout, Side side)
    {
        super();
        this.layout = layout;
        this.side = side;
        fed = new boolean[layout.size()];
        powered = new boolean[fed.length];
        tripped = new boolean[fed.length];
        waiting = new boolean[fed.length];
        sections = new int[fed.length];
        circuits = new int[fed.length];
        distances = new double[fed.length];
        damps = new boolean[fed.length];
        voltages = new double[fed.length];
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
        layout.place(footprint, side, kind);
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
        layout.remove(footprint, side);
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
            waiting[i] |= fed[i] && !before[i] && draws(i);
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
     * Note where the board is humid.
     * 
     * @param humid The footprints that are.
     */
    public void dampen(boolean[] humid)
    {
        if (!Arrays.equals(damps, humid))
        {
            System.arraycopy(humid, 0, damps, 0, damps.length);
            compute();
        }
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
            if (distance < best && layout.getFootprint(i).contains(x, y, margin))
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
        return layout.getFootprint(footprint);
    }

    /**
     * Check if a footprint has no component.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if it has none.
     */
    public boolean isEmpty(int footprint)
    {
        return layout.isEmpty(footprint);
    }

    /**
     * Get the name of the component on a footprint.
     * 
     * @param footprint The footprint.
     * @return The name, empty if none.
     */
    public String getPart(int footprint)
    {
        return layout.getPart(footprint);
    }

    /**
     * Get the component of the player on a footprint.
     * 
     * @param footprint The footprint.
     * @return The component, <code>null</code> if the player has none there.
     */
    public ComponentKind getKind(int footprint)
    {
        return layout.getSide(footprint) == side ? layout.getKind(footprint) : null;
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
     * Check if a footprint holds a fuse the power can go through, the player's or the device's.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if it does.
     */
    public boolean isFuse(int footprint)
    {
        return isOpen(footprint) && ComponentKind.FUSE.getPart().equals(layout.getPart(footprint));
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
        for (int i = 0; i < layout.getTraceCount() && !splits; i++)
        {
            final int other = layout.getOther(i, footprint);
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
        for (int i = 0; i < layout.getTraceCount() && !blown; i++)
        {
            final int other = layout.getOther(i, footprint);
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
        return layout.isSourced(footprint);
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
        for (int i = 0; i < layout.getTraceCount() && !linked; i++)
        {
            final int other = layout.getOther(i, footprint);
            linked = isOn(other);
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
        final int start = layout.getStart(trace);
        final int end = layout.getEnd(trace);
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
        final ComponentKind kind = getKind(footprint);
        return powered[footprint] && kind != null ? kind.getRadius() * voltages[footprint] : 0.0;
    }

    /**
     * Get the voltage of a component.
     * 
     * @param footprint The footprint.
     * @return The voltage, 1 when it is whole and 0 without power.
     */
    public double getVoltage(int footprint)
    {
        return voltages[footprint];
    }

    /**
     * Check if a footprint is humid.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if it is.
     */
    public boolean isDamp(int footprint)
    {
        return damps[footprint];
    }

    /**
     * Check if a powered component of the player acts on a place.
     * 
     * @param x The horizontal place, in cells.
     * @param y The vertical place, in cells.
     * @param kind The component.
     * @return <code>true</code> if one reaches it.
     */
    public boolean isNear(double x, double y, ComponentKind kind)
    {
        boolean near = false;
        for (int i = 0; i < powered.length && !near; i++)
        {
            if (powered[i] && getKind(i) == kind)
            {
                final double dx = x - getX(i);
                final double dy = y - getY(i);
                near = dx * dx + dy * dy <= kind.getReach() * kind.getReach();
            }
        }
        return near;
    }

    /**
     * Get the center of a footprint, horizontally.
     * 
     * @param footprint The footprint.
     * @return The place in cells.
     */
    public double getX(int footprint)
    {
        return layout.getFootprint(footprint).getCenterX();
    }

    /**
     * Get the center of a footprint, vertically.
     * 
     * @param footprint The footprint.
     * @return The place in cells.
     */
    public double getY(int footprint)
    {
        return layout.getFootprint(footprint).getCenterY();
    }

    /**
     * Get the number of times the grid changed, or what the enemy has on the board: what is drawn and can be ordered is
     * the same while this is.
     * 
     * @return The count, 1 at the start.
     */
    public int getChanges()
    {
        return changes + layout.getChanges();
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
            sections[i] = !isOpen(i) || isFuse(i) ? NONE : i;
            circuits[i] = fed[i] ? i : NONE;
        }
        gather(sections);
        gather(circuits);
        measure();
        changes++;
    }

    /**
     * Measure the voltage of what the power reaches.
     */
    private void measure()
    {
        for (int i = 0; i < distances.length; i++)
        {
            distances[i] = gives(i) ? 0.0 : Double.MAX_VALUE;
        }
        reach();
        for (int i = 0; i < voltages.length; i++)
        {
            voltages[i] = fed[i] ? getVoltage(i, distances[i]) : 0.0;
        }
    }

    /**
     * Check if a footprint holds a Transformer of the player that works.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if it does.
     */
    private boolean gives(int footprint)
    {
        return layout.isSourced(footprint) && getKind(footprint) == ComponentKind.TRANSFORMER && !tripped[footprint];
    }

    /**
     * Find the shortest way of the power along the traces to each component that it reaches.
     */
    private void reach()
    {
        boolean shortens = true;
        while (shortens)
        {
            shortens = false;
            for (int i = 0; i < layout.getTraceCount(); i++)
            {
                final int start = layout.getStart(i);
                final int end = layout.getEnd(i);
                if (isOn(start) && isOn(end))
                {
                    shortens |= shorten(start, end, layout.getLength(i)) || shorten(end, start, layout.getLength(i));
                }
            }
        }
    }

    /**
     * Shorten the way of the power to a footprint, if it is shorter through a trace.
     * 
     * @param from The footprint the trace comes from.
     * @param to The other one.
     * @param length The length of the trace.
     * @return <code>true</code> if it is shorter.
     */
    private boolean shorten(int from, int to, double length)
    {
        final boolean shorter = distances[from] + length < distances[to];
        if (shorter)
        {
            distances[to] = distances[from] + length;
        }
        return shorter;
    }

    /**
     * Get the voltage at the end of a length of trace.
     * 
     * @param footprint The footprint.
     * @param distance The length of trace.
     * @return The voltage.
     */
    private double getVoltage(int footprint, double distance)
    {
        final double left = Math.max(LEAST, 1.0 - FALL * Math.max(0.0, distance - WHOLE));
        final double restored = isNear(getX(footprint), getY(footprint), ComponentKind.TRANSISTOR) ? 1.0 : left;
        return damps[footprint] ? restored - DAMP : restored;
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
            for (int i = 0; i < layout.getTraceCount(); i++)
            {
                final int first = layout.getStart(i);
                final int last = layout.getEnd(i);
                final int start = first >= 0 ? groups[first] : NONE;
                final int end = last >= 0 ? groups[last] : NONE;
                if (start != end && start != NONE && end != NONE)
                {
                    final int lowest = Math.min(start, end);
                    groups[first] = lowest;
                    groups[last] = lowest;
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
            fed[i] = gives(i);
        }
        boolean spreads = true;
        while (spreads)
        {
            spreads = false;
            for (int i = 0; i < layout.getTraceCount(); i++)
            {
                if (spread(layout.getStart(i), layout.getEnd(i)) || spread(layout.getEnd(i), layout.getStart(i)))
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
     * Check if a footprint is of the grid: it holds a component, the player's or the device's.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if it does.
     */
    private boolean isOpen(int footprint)
    {
        return !isEmpty(footprint) && layout.getSide(footprint) != side.getOther();
    }

    /**
     * Check if a footprint holds a component of the player that draws current.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if it does.
     */
    private boolean draws(int footprint)
    {
        final ComponentKind kind = getKind(footprint);
        return kind != null && kind.getDraw() > 0;
    }

    /**
     * Check if the power can go through a footprint: it holds a component that is not tripped.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if it can.
     */
    private boolean carries(int footprint)
    {
        return isOpen(footprint) && !tripped[footprint];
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
        return isOn(to) && (from == Layout.SOURCE || isOn(from));
    }
}
