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
 * The state of a board before the players change it: where it is wet and where a light of the outside reaches it.
 * 
 * @param humid The humid zones.
 * @param lit The lit zones.
 */
public record Ambience(List<Zone> humid, List<Zone> lit)
{
    /** A dry and dark board. */
    public static final Ambience NONE = new Ambience(List.of(), List.of());

    /**
     * Create the state.
     */
    public Ambience
    {
        humid = List.copyOf(humid);
        lit = List.copyOf(lit);
    }
}
