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

/**
 * A component standing on a footprint at the start of a match.
 * 
 * @param footprint The footprint.
 * @param part The name of the component.
 * @param owned <code>true</code> if it is the player's, <code>false</code> if it is a part of the device itself.
 * @param copper The copper a Smelter can extract from it, 0 for none.
 */
public record Placement(Footprint footprint, String part, boolean owned, int copper)
{
    /**
     * Create the placement.
     * 
     * @throws IllegalArgumentException If the copper is below 0.
     */
    public Placement
    {
        if (copper < 0)
        {
            throw new IllegalArgumentException("Copper below 0: " + copper);
        }
    }
}
