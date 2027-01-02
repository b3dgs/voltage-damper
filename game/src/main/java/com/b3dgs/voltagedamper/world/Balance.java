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

import java.util.Arrays;
import java.util.List;

import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;

/**
 * The balance of the current: what the Transformers give against what is drawn, in all and in each section and circuit
 * of the grid. The supply is shared by a whole circuit, and the load is the one of each section, so that the fuses
 * choose what an overload takes away.
 */
final class Balance
{
    /** No section. */
    static final int NONE = PowerGrid.NONE;

    /** The player. */
    private final Side side;
    /** The grid of power. */
    private final PowerGrid grid;
    /** The current given to each circuit, in milliamperes, at its number. */
    private final int[] supplies;
    /** The current drawn from each circuit, in milliamperes, at its number. */
    private final int[] demands;
    /** The current drawn from each section, in milliamperes, at its number. */
    private final int[] loads;
    /** A powered component of each section, at its number. */
    private final int[] members;
    /** What gives current in each section, at its number. */
    private final boolean[] giving;
    /** The current each component draws, in milliamperes. */
    private final int[] currents;
    /** What the reserves hold up for now, of the circuits that draw more than they are given. */
    private final boolean[] held;
    /** The current given in all, in milliamperes. */
    private int supply;
    /** The current drawn in all, in milliamperes. */
    private int load;

    /**
     * Create the balance, nothing measured yet.
     * 
     * @param side The player.
     * @param grid The grid of power.
     */
    Balance(Side side, PowerGrid grid)
    {
        super();
        this.side = side;
        this.grid = grid;
        supplies = new int[grid.size()];
        demands = new int[grid.size()];
        loads = new int[grid.size()];
        members = new int[grid.size()];
        giving = new boolean[grid.size()];
        currents = new int[grid.size()];
        held = new boolean[grid.size()];
    }

    /**
     * Measure the current given and drawn. A Microprocessor draws its current while it makes a unit, a Chipset while it
     * researches, several times as much when they are overclocked, a spark gap while it arcs, any other component while
     * it is powered, and each one draws its peak when it starts again. A unit draws its own from the component whose
     * field feeds it: it lives on its charge elsewhere.
     * 
     * @param units The units of both players.
     * @param factors How many times its current each component draws, 0 for what has nothing to do.
     * @param gains What the thermopiles give, in milliamperes.
     * @param breaker What starts again.
     */
    void measure(List<Unit> units, int[] factors, int[] gains, Breaker breaker)
    {
        Arrays.fill(supplies, 0);
        Arrays.fill(demands, 0);
        Arrays.fill(loads, 0);
        Arrays.fill(giving, false);
        Arrays.fill(currents, 0);
        Arrays.fill(held, false);
        supply = 0;
        load = 0;
        for (int i = 0; i < grid.size(); i++)
        {
            final ComponentKind kind = grid.getKind(i);
            if (kind != null && kind != ComponentKind.FUSE && grid.isPowered(i))
            {
                final int given = kind.getSupply() + gains[i];
                supply += given;
                supplies[grid.getCircuit(i)] += given;
                giving[grid.getSection(i)] |= kind.getSupply() > 0;
                currents[i] = (breaker.isStarting(i) ? Breaker.PEAK : factors[i]) * kind.getDraw();
                draw(i, currents[i]);
            }
        }
        measureUnits(units);
    }

    /**
     * Measure the current the units of the player draw.
     * 
     * @param units The units of both players.
     */
    private void measureUnits(List<Unit> units)
    {
        for (int i = 0; i < units.size(); i++)
        {
            final Unit unit = units.get(i);
            final boolean fed = unit.getSide() == side && !unit.isLost() && unit.isControlled();
            final int feeder = fed ? grid.findFeeder(unit.getX(), unit.getY()) : NONE;
            if (feeder != NONE)
            {
                final UnitKind kind = unit.getKind();
                draw(feeder, unit.isMoving() || unit.isWorking() ? kind.getDraw() : kind.getRestDraw());
            }
        }
    }

    /**
     * Find the section an overload trips, in a circuit that draws more than it is given: the one that draws the most
     * among those behind a fuse, without a Transformer, or else among the others.
     * 
     * @return The section, {@link #NONE} without an overload.
     */
    int findOverload()
    {
        int found = NONE;
        for (int i = 0; i < loads.length; i++)
        {
            if (isOverloaded(i) && (found == NONE || isBefore(i, found)))
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Check if a section draws from a circuit that is overloaded.
     * 
     * @param section The section.
     * @return <code>true</code> if it does.
     */
    private boolean isOverloaded(int section)
    {
        final int circuit = loads[section] > 0 ? grid.getCircuit(members[section]) : NONE;
        return circuit != NONE && demands[circuit] > supplies[circuit] && !held[circuit];
    }

    /**
     * Get what is missing to a circuit.
     * 
     * @param circuit The circuit.
     * @return The current drawn over the one given, in milliamperes, below 0 for what is left.
     */
    int getExcess(int circuit)
    {
        return demands[circuit] - supplies[circuit];
    }

    /**
     * Note that the reserves give what is missing to a circuit, until the next measure.
     * 
     * @param circuit The circuit.
     */
    void hold(int circuit)
    {
        held[circuit] = true;
    }

    /**
     * Get how much a component works: the current it draws in times its own, or for a Transformer the share of the
     * supply of its circuit that is drawn.
     * 
     * @param footprint The footprint of a powered component of the player.
     * @return The effort, 0 for a component that draws nothing.
     */
    double getEffort(int footprint)
    {
        final ComponentKind kind = grid.getKind(footprint);
        final int circuit = grid.getCircuit(footprint);
        final double effort;
        if (kind == ComponentKind.TRANSFORMER)
        {
            effort = demands[circuit] / (double) supplies[circuit];
        }
        else
        {
            effort = kind.getDraw() == 0 ? 0.0 : currents[footprint] / (double) kind.getDraw();
        }
        return effort;
    }

    /**
     * Check if an overload trips a section before another one.
     * 
     * @param section The section.
     * @param other The other one.
     * @return <code>true</code> if it does.
     */
    private boolean isBefore(int section, int other)
    {
        return giving[section] == giving[other] ? loads[section] > loads[other] : giving[other];
    }

    /**
     * Get the current given.
     * 
     * @return The current in milliamperes.
     */
    int getSupply()
    {
        return supply;
    }

    /**
     * Get the current drawn.
     * 
     * @return The current in milliamperes.
     */
    int getLoad()
    {
        return load;
    }

    /**
     * Get the load of the circuit that is the nearest to an overload.
     * 
     * @return Its share of the supply of the circuit, over 1 in an overload, 0 if nothing is drawn.
     */
    double getStress()
    {
        double stress = 0.0;
        for (int i = 0; i < demands.length; i++)
        {
            if (supplies[i] > 0)
            {
                stress = Math.max(stress, demands[i] / (double) supplies[i]);
            }
        }
        return stress;
    }

    /**
     * Count a current drawn.
     * 
     * @param footprint The footprint of the component it is drawn from.
     * @param current The current in milliamperes.
     */
    private void draw(int footprint, int current)
    {
        load += current;
        loads[grid.getSection(footprint)] += current;
        members[grid.getSection(footprint)] = footprint;
        demands[grid.getCircuit(footprint)] += current;
    }
}
