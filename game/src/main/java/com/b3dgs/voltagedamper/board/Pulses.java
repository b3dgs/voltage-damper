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
package com.b3dgs.voltagedamper.board;

import java.util.List;

/**
 * The pulses of current of a board: one per trace, running from its first point to its last, then again after a
 * rest. They change only in {@link #update(double)} and depend on nothing but the board and the steps played.
 */
public final class Pulses
{
    /** A trace at least this wide carries power, in cells. */
    public static final double POWER_WIDTH = 0.25;
    /** Speed of a pulse of power, in cells per second. */
    private static final double POWER_SPEED = 7.0;
    /** Speed of a pulse of signal, in cells per second. */
    private static final double SIGNAL_SPEED = 11.0;
    /** Shortest rest between two runs, as a distance in cells. */
    private static final double REST = 2.0;
    /** What each rank of trace adds to the rest, in cells. */
    private static final double REST_STEP = 1.7;
    /** Number of different rests. */
    private static final int RESTS = 5;
    /** What each rank of trace adds to the first start, as a share of its run. */
    private static final double START_STEP = 0.37;

    /** The traces. */
    private final List<Trace> traces;
    /** The distance run by each pulse since the first point of its trace, in cells, past its length while it rests. */
    private final double[] distances;
    /** The distance of a whole run of each pulse with its rest, in cells. */
    private final double[] runs;

    /**
     * Create the pulses of a board, each at its first place.
     * 
     * @param board The board.
     */
    public Pulses(Board board)
    {
        super();
        traces = board.traces();
        distances = new double[traces.size()];
        runs = new double[traces.size()];
        for (int i = 0; i < runs.length; i++)
        {
            runs[i] = traces.get(i).getLength() + REST + i % RESTS * REST_STEP;
            final double start = i * START_STEP;
            distances[i] = (start - Math.floor(start)) * runs[i];
        }
    }

    /**
     * Advance the pulses by one fixed step.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(double stepSeconds)
    {
        for (int i = 0; i < distances.length; i++)
        {
            final double next = distances[i] + (isPower(i) ? POWER_SPEED : SIGNAL_SPEED) * stepSeconds;
            distances[i] = next >= runs[i] ? next - runs[i] : next;
        }
    }

    /**
     * Get the number of pulses.
     * 
     * @return The count, one per trace.
     */
    public int size()
    {
        return distances.length;
    }

    /**
     * Check if a pulse runs on a trace of power.
     * 
     * @param pulse The rank of the pulse.
     * @return <code>true</code> for power, <code>false</code> for signal.
     */
    public boolean isPower(int pulse)
    {
        return traces.get(pulse).getWidth() >= POWER_WIDTH;
    }

    /**
     * Check if a pulse is on its trace, or rests before its next run.
     * 
     * @param pulse The rank of the pulse.
     * @return <code>true</code> if it is on its trace.
     */
    public boolean isRunning(int pulse)
    {
        return distances[pulse] <= traces.get(pulse).getLength();
    }

    /**
     * Get the distance a pulse ran on its trace.
     * 
     * @param pulse The rank of the pulse.
     * @return The distance from the first point of the trace, in cells.
     */
    public double getDistance(int pulse)
    {
        return distances[pulse];
    }

    /**
     * Get the horizontal place of a pulse, or of a point of its trail.
     * 
     * @param pulse The rank of the pulse.
     * @param behind The distance behind the pulse, in cells.
     * @return The place in cells.
     */
    public double getX(int pulse, double behind)
    {
        return traces.get(pulse).getX(distances[pulse] - behind);
    }

    /**
     * Get the vertical place of a pulse, or of a point of its trail.
     * 
     * @param pulse The rank of the pulse.
     * @param behind The distance behind the pulse, in cells.
     * @return The place in cells.
     */
    public double getY(int pulse, double behind)
    {
        return traces.get(pulse).getY(distances[pulse] - behind);
    }
}
