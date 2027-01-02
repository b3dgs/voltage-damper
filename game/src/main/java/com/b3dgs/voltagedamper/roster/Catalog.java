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
package com.b3dgs.voltagedamper.roster;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * All that a player can order.
 */
public final class Catalog
{
    /** The components, the units, the upgrades and the boosts. */
    private static final List<Buildable> ALL = create();

    /**
     * Create the list.
     * 
     * @return All that can be ordered.
     */
    private static List<Buildable> create()
    {
        final List<Buildable> all = new ArrayList<>();
        Collections.addAll(all, ComponentKind.values());
        Collections.addAll(all, UnitKind.values());
        Collections.addAll(all, Upgrade.values());
        Collections.addAll(all, Boost.values());
        return List.copyOf(all);
    }

    /**
     * Get all that can be ordered.
     * 
     * @return The components, the units, the upgrades and the boosts, in this order.
     */
    public static List<Buildable> getAll()
    {
        return ALL;
    }

    /**
     * Private constructor.
     */
    private Catalog()
    {
        super();
    }
}
