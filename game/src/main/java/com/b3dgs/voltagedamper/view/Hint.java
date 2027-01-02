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

/**
 * What the interface tells the player about the copper of a component, over it.
 */
public enum Hint
{
    /** How to extract it, until the player does. */
    EXTRACT("extract"),
    /** It is out of the field of power. */
    FIELD("field"),
    /** No Smelter is free to go there. */
    SMELTER("smelter");

    /** The name of the hint, the end of the key of its text. */
    private final String name;

    /**
     * Create the hint.
     * 
     * @param name The name of the hint.
     */
    Hint(String name)
    {
        this.name = name;
    }

    /**
     * Get the name of the hint.
     * 
     * @return The end of the key of its text.
     */
    public String getName()
    {
        return name;
    }
}
