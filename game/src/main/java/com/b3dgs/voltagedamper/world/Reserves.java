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
package com.b3dgs.voltagedamper.world;

import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.Storage;

/**
 * The current that the capacitors and the supercapacitors of a player hold. When a load is over the supply, they give
 * what is missing, all or nothing, so that nothing trips while they last. They fill with what the load leaves of the
 * supply.
 */
public final class Reserves
{
    /** The grid of power. */
    private final PowerGrid grid;
    /** The balance of the current. */
    private final Balance balance;
    /** What each footprint holds, in milliamperes times seconds. */
    private final double[] charges;

    /**
     * Create the reserves, empty.
     * 
     * @param grid The grid of power.
     * @param balance The balance of the current.
     */
    Reserves(PowerGrid grid, Balance balance)
    {
        super();
        this.grid = grid;
        this.balance = balance;
        charges = new double[grid.size()];
    }

    /**
     * Forget what a component held, that is no longer there.
     * 
     * @param footprint Its footprint.
     */
    void forget(int footprint)
    {
        charges[footprint] = 0.0;
    }

    /**
     * Give what is missing to the circuits over their supply, and take from the others.
     * 
     * @param stepSeconds The duration of the step in seconds.
     */
    void update(double stepSeconds)
    {
        for (int i = 0; i < charges.length; i++)
        {
            if (grid.getCircuit(i) == i)
            {
                final int excess = balance.getExcess(i);
                if (excess > 0)
                {
                    give(i, excess, stepSeconds);
                }
                else
                {
                    take(i, -excess, stepSeconds);
                }
            }
        }
    }

    /**
     * Give a current to a circuit, if its components can.
     * 
     * @param circuit The circuit.
     * @param missing The current, in milliamperes.
     * @param stepSeconds The duration of the step in seconds.
     */
    private void give(int circuit, int missing, double stepSeconds)
    {
        double most = 0.0;
        for (int i = circuit; i < charges.length; i++)
        {
            most += grid.getCircuit(i) == circuit ? getMost(i, stepSeconds) : 0.0;
        }
        if (most >= missing)
        {
            for (int i = circuit; i < charges.length; i++)
            {
                if (grid.getCircuit(i) == circuit)
                {
                    charges[i] -= getMost(i, stepSeconds) * missing / most * stepSeconds;
                }
            }
            balance.hold(circuit);
        }
    }

    /**
     * Fill the components of a circuit.
     * 
     * @param circuit The circuit.
     * @param spare What its load leaves of its supply, in milliamperes.
     * @param stepSeconds The duration of the step in seconds.
     */
    private void take(int circuit, int spare, double stepSeconds)
    {
        int left = spare;
        for (int i = circuit; i < charges.length && left > 0; i++)
        {
            final Storage storage = grid.getCircuit(i) == circuit ? getStorage(i) : null;
            if (storage != null && charges[i] < storage.getCapacity())
            {
                final int taken = Math.min(left, storage.refill());
                charges[i] = Math.min(storage.getCapacity(), charges[i] + taken * stepSeconds);
                left -= taken;
            }
        }
    }

    /**
     * Get the most a component can give now.
     * 
     * @param footprint Its footprint.
     * @param stepSeconds The duration of the step in seconds.
     * @return The current in milliamperes.
     */
    private double getMost(int footprint, double stepSeconds)
    {
        final Storage storage = getStorage(footprint);
        return storage == null ? 0.0 : Math.min(storage.current(), charges[footprint] / stepSeconds);
    }

    /**
     * Get what a component can hold.
     * 
     * @param footprint Its footprint.
     * @return What it can hold, <code>null</code> if it is not powered or holds nothing.
     */
    private Storage getStorage(int footprint)
    {
        final ComponentKind kind = grid.getKind(footprint);
        return kind == null || !grid.isPowered(footprint) ? null : kind.getStorage();
    }

    /**
     * Get the share a component holds of all it can.
     * 
     * @param footprint Its footprint.
     * @return The share from 0 to 1, 0 for a component that holds no current.
     */
    public double getLevel(int footprint)
    {
        final ComponentKind kind = grid.getKind(footprint);
        final Storage storage = kind == null ? null : kind.getStorage();
        return storage == null ? 0.0 : charges[footprint] / storage.getCapacity();
    }
}
