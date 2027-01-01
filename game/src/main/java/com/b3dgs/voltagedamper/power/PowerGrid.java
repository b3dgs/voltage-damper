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

import java.util.List;

import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.Placement;
import com.b3dgs.voltagedamper.board.Source;
import com.b3dgs.voltagedamper.board.Trace;

/**
 * The grid of the player over the components of a board. A Transformer joined to a source by a trace is powered, and
 * the power goes on along the traces through every component in place. A powered Transformer and a powered relay diode
 * give a field, a disc around them where the units of the player obey: no power, no control. A component is known by
 * its rank among the placements of the board. The state changes only in {@link #toggle(int)}.
 */
public final class PowerGrid
{
    /** The name of the component that diverts a source. */
    public static final String TRANSFORMER = "transformer";
    /** The name of the component that extends the field. */
    public static final String RELAY = "diode";
    /** Radius of the field of a Transformer, in cells. */
    public static final double TRANSFORMER_RADIUS = 15.0;
    /** Radius of the field of a relay diode, in cells. */
    public static final double RELAY_RADIUS = 5.0;
    /** No component. */
    public static final int NONE = -1;
    /** The end of a trace that is on a source. */
    private static final int SOURCE = -2;
    /** How far the end of a trace can be from a source it joins, in cells. */
    private static final double JOINED = 0.1;

    /** The components in place. */
    private final List<Placement> placements;
    /** The component at the first end of each trace, or {@link #NONE} or {@link #SOURCE}. */
    private final int[] starts;
    /** The component at the last end of each trace, or {@link #NONE} or {@link #SOURCE}. */
    private final int[] ends;
    /** What is joined to a source and diverts it. */
    private final boolean[] fed;
    /** What is switched off. */
    private final boolean[] off;
    /** What is powered. */
    private final boolean[] powered;
    /** The number of changes since the start. */
    private int changes;

    /**
     * Create the grid of a board, every component switched on.
     * 
     * @param board The board.
     */
    public PowerGrid(Board board)
    {
        super();
        placements = board.placements();
        fed = new boolean[placements.size()];
        off = new boolean[placements.size()];
        powered = new boolean[placements.size()];
        final List<Trace> traces = board.traces();
        starts = new int[traces.size()];
        ends = new int[traces.size()];
        for (int i = 0; i < starts.length; i++)
        {
            final Trace trace = traces.get(i);
            final double length = trace.getLength();
            starts[i] = findEnd(board.sources(), trace.getX(0.0), trace.getY(0.0));
            ends[i] = findEnd(board.sources(), trace.getX(length), trace.getY(length));
            feed(starts[i], ends[i]);
            feed(ends[i], starts[i]);
        }
        compute();
    }

    /**
     * Switch a relay diode off, or on again. A relay switched off is as one destroyed: it gives no field, and what it
     * fed is fed no more.
     * 
     * @param component The component.
     * @throws IllegalArgumentException If the component is not a relay diode.
     */
    public void toggle(int component)
    {
        if (!isRelay(component))
        {
            throw new IllegalArgumentException("Not a relay: " + placements.get(component));
        }
        off[component] = !off[component];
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
        boolean inside = false;
        for (int i = 0; i < powered.length && !inside; i++)
        {
            final double radius = getRadius(i);
            final double dx = x - getX(i);
            final double dy = y - getY(i);
            inside = radius > 0.0 && dx * dx + dy * dy <= radius * radius;
        }
        return inside;
    }

    /**
     * Find the relay diode at a place.
     * 
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @param margin How far around its footprint a relay is still found, in cells.
     * @return The component, {@link #NONE} if none.
     */
    public int findRelay(double x, double y, double margin)
    {
        int found = NONE;
        for (int i = 0; i < powered.length && found == NONE; i++)
        {
            if (isRelay(i) && contains(placements.get(i).footprint(), x, y, margin))
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Get the number of components.
     * 
     * @return The count.
     */
    public int size()
    {
        return powered.length;
    }

    /**
     * Check if a component is a relay diode.
     * 
     * @param component The component.
     * @return <code>true</code> if it is one.
     */
    public boolean isRelay(int component)
    {
        return RELAY.equals(placements.get(component).part());
    }

    /**
     * Check if a component is powered.
     * 
     * @param component The component.
     * @return <code>true</code> if it is.
     */
    public boolean isPowered(int component)
    {
        return powered[component];
    }

    /**
     * Check if a component is switched off.
     * 
     * @param component The component.
     * @return <code>true</code> if it is.
     */
    public boolean isOff(int component)
    {
        return off[component];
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
     * @param component The component.
     * @return The radius in cells, 0 if it gives none.
     */
    public double getRadius(int component)
    {
        double radius = 0.0;
        if (powered[component])
        {
            if (isRelay(component))
            {
                radius = RELAY_RADIUS;
            }
            else if (TRANSFORMER.equals(placements.get(component).part()))
            {
                radius = TRANSFORMER_RADIUS;
            }
        }
        return radius;
    }

    /**
     * Get the center of a component, horizontally.
     * 
     * @param component The component.
     * @return The place in cells.
     */
    public double getX(int component)
    {
        return placements.get(component).footprint().getCenterX();
    }

    /**
     * Get the center of a component, vertically.
     * 
     * @param component The component.
     * @return The place in cells.
     */
    public double getY(int component)
    {
        return placements.get(component).footprint().getCenterY();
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
     * @return The component, {@link #SOURCE} or {@link #NONE}.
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
        for (int i = 0; i < placements.size() && found == NONE; i++)
        {
            if (contains(placements.get(i).footprint(), x, y, 0.0))
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Feed a Transformer joined to a source.
     * 
     * @param source An end of a trace.
     * @param component The other end.
     */
    private void feed(int source, int component)
    {
        if (source == SOURCE && component >= 0 && TRANSFORMER.equals(placements.get(component).part()))
        {
            fed[component] = true;
        }
    }

    /**
     * Find what is powered: the Transformers on a source, then all they reach along the traces.
     */
    private void compute()
    {
        for (int i = 0; i < powered.length; i++)
        {
            powered[i] = fed[i] && !off[i];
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
        changes++;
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
        final boolean spreads = isOn(from) && to >= 0 && !powered[to] && !off[to];
        if (spreads)
        {
            powered[to] = true;
        }
        return spreads;
    }

    /**
     * Check if the end of a trace is a powered component.
     * 
     * @param end A component, a source or nothing.
     * @return <code>true</code> if it is.
     */
    private boolean isOn(int end)
    {
        return end >= 0 && powered[end];
    }

    /**
     * Check if the current runs from an end of a trace to the other.
     * 
     * @param from A component or a source.
     * @param to The other end.
     * @return <code>true</code> if it does.
     */
    private boolean isLive(int from, int to)
    {
        return isOn(to) && (from == SOURCE || isOn(from));
    }

    /**
     * Check if a footprint holds a place.
     * 
     * @param footprint The footprint.
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @param margin What is added around the footprint, in cells.
     * @return <code>true</code> if it does.
     */
    private static boolean contains(Footprint footprint, double x, double y, double margin)
    {
        return Math.abs(x - footprint.getCenterX()) <= footprint.width() / 2.0 + margin
               && Math.abs(y - footprint.getCenterY()) <= footprint.height() / 2.0 + margin;
    }
}
