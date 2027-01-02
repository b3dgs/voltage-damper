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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * Test {@link ComponentKind} and {@link UnitKind}.
 */
final class RosterTest
{
    /**
     * Create the test.
     */
    RosterTest()
    {
        super();
    }

    /**
     * Check what is true of all that the player pays for.
     * 
     * @param kind What is built.
     */
    private static void check(Buildable kind)
    {
        assertTrue(kind.getCost() > 0, kind.getPart());
        assertTrue(kind.getTime() > 0.0, kind.getPart());
        assertTrue(kind.getDraw() >= 0, kind.getPart());
    }

    /**
     * Test the components, found by their name.
     */
    @Test
    void testComponents()
    {
        for (final ComponentKind kind : ComponentKind.values())
        {
            check(kind);
            assertEquals(kind, ComponentKind.of(kind.getPart()));
        }

        assertTrue(ComponentKind.TRANSFORMER.getSupply() > 0);
        assertEquals(0, ComponentKind.RELAY.getSupply());
        assertThrows(IllegalArgumentException.class, () -> ComponentKind.of("valve"));
    }

    /**
     * Test that a capacitor holds what it gives in its time, and that no other component holds any.
     */
    @Test
    void testStorage()
    {
        final Storage peak = ComponentKind.CAPACITOR.getStorage();
        final Storage stock = ComponentKind.SUPERCAPACITOR.getStorage();

        assertEquals(peak.current() * peak.time(), peak.getCapacity());
        assertTrue(stock.getCapacity() > peak.getCapacity());
        assertNull(ComponentKind.RELAY.getStorage());
    }

    /**
     * Test that the catalog has all that can be ordered once, the overclock for no copper.
     */
    @Test
    void testCatalog()
    {
        final int count = ComponentKind.values().length
                          + UnitKind.values().length
                          + Upgrade.values().length
                          + Boost.values().length;

        assertEquals(count, Set.copyOf(Catalog.getAll()).size());
        assertEquals(count, Catalog.getAll().size());
        check(Upgrade.PHOTOCELLS);
        assertEquals(0, Boost.OVERCLOCK.getCost());
        assertEquals(0, Boost.OVERCLOCK.getDraw());
        assertTrue(Boost.OVERCLOCK.getTime() > 0.0);
    }

    /**
     * Test the units, found by their name, which draw less at rest.
     */
    @Test
    void testUnits()
    {
        for (final UnitKind kind : UnitKind.values())
        {
            check(kind);
            assertEquals(kind, UnitKind.of(kind.getPart()));
            assertTrue(kind.getRestDraw() > 0 && kind.getRestDraw() < kind.getDraw());
        }

        assertThrows(IllegalArgumentException.class, () -> UnitKind.of("stranger"));
    }
}
