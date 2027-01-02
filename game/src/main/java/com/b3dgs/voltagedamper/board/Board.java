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
 * A board: its size in cells, X to the right and Y up from its bottom left corner, its traces, its footprints, its
 * sources, and the components and the units standing on it at the start of a match.
 * 
 * @param name The name, the start of the names of its pictures.
 * @param width The width in cells.
 * @param height The height in cells.
 * @param footprints The footprints.
 * @param traces The traces.
 * @param placements The components in place.
 * @param sources The sources of power.
 * @param units The units in place.
 * @param ambience Where it is humid and lit.
 */
public record Board(String name, int width, int height, List<Footprint> footprints, List<Trace> traces,
                    List<Placement> placements, List<Source> sources, List<UnitStart> units,
                    Ambience ambience)
{
    /**
     * Create the board.
     * 
     * @throws IllegalArgumentException If the size is not positive, or a unit stands out of the board.
     */
    public Board
    {
        if (width <= 0 || height <= 0)
        {
            throw new IllegalArgumentException("Invalid board size: " + width + "x" + height);
        }
        for (final UnitStart unit : units)
        {
            if (unit.x() < 0 || unit.x() >= width || unit.y() < 0 || unit.y() >= height)
            {
                throw new IllegalArgumentException("Unit out of the board: " + unit);
            }
        }
        footprints = List.copyOf(footprints);
        traces = List.copyOf(traces);
        placements = List.copyOf(placements);
        sources = List.copyOf(sources);
        units = List.copyOf(units);
    }

    /**
     * Create a dry and dark board.
     * 
     * @param name The name, the start of the names of its pictures.
     * @param width The width in cells.
     * @param height The height in cells.
     * @param footprints The footprints.
     * @param traces The traces.
     * @param placements The components in place.
     * @param sources The sources of power.
     * @param units The units in place.
     */
    public Board(String name, int width, int height, List<Footprint> footprints, List<Trace> traces,
                 List<Placement> placements, List<Source> sources, List<UnitStart> units)
    {
        this(name, width, height, footprints, traces, placements, sources, units, Ambience.NONE);
    }
}
