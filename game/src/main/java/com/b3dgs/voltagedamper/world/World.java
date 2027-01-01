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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.Placement;
import com.b3dgs.voltagedamper.board.UnitStart;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.Buildable;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;

/**
 * The state of a match on a board: the grid of power of the player, its copper, its units, and what they build. It
 * changes only by an order and in {@link #update(double)}: the same ones at the same steps give the same match
 * everywhere. What is counted, copper and milliamperes, is whole.
 */
public final class World
{
    /** No unit. */
    public static final int NONE = -1;
    /** The copper of the player at the start. */
    public static final int START_COPPER = 300;
    /** The copper a Smelter extracts at once. */
    public static final int EXTRACTED = 4;
    /** The time a Smelter takes to extract it, in seconds. */
    public static final double EXTRACT_TIME = 0.5;
    /** How far from a footprint a unit works on it, in cells. */
    private static final double BESIDE = 1.0;
    /** The components the player builds. */
    private static final ComponentKind[] COMPONENTS = ComponentKind.values();

    /** The grid of power. */
    private final PowerGrid grid;
    /** The current given and drawn. */
    private final Balance balance;
    /** What tripped, and what starts again. */
    private final Breaker breaker;
    /** The ways of the units. */
    private final Router router;
    /** The units. */
    private final List<Unit> units = new ArrayList<>();
    /** The copper left in the component of each footprint. */
    private final int[] deposits;
    /** The component being soldered on each footprint, <code>null</code> for none. */
    private final Site[] sites;
    /** The workshop of each Microprocessor of the player, <code>null</code> elsewhere. */
    private final Workshop[] workshops;
    /** The number of cells of the board. */
    private final int cells;
    /** The copper of the player. */
    private int copper = START_COPPER;

    /**
     * Create the match at its start.
     * 
     * @param board The board.
     * @throws IllegalArgumentException If a unit or a component of the player is unknown.
     */
    public World(Board board)
    {
        super();
        cells = board.width() * board.height();
        grid = new PowerGrid(board);
        balance = new Balance(grid);
        breaker = new Breaker(grid);
        router = new Router(board, units);
        deposits = new int[grid.size()];
        sites = new Site[grid.size()];
        workshops = new Workshop[grid.size()];
        for (final Placement placement : board.placements())
        {
            final int footprint = board.footprints().indexOf(placement.footprint());
            deposits[footprint] = placement.copper();
            open(footprint);
        }
        for (final UnitStart start : board.units())
        {
            add(UnitKind.of(start.kind()), start.x(), start.y());
        }
        balance.measure(units, workshops, breaker);
    }

    /**
     * Advance the match by one fixed step.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(double stepSeconds)
    {
        for (int i = 0; i < units.size(); i++)
        {
            final Unit unit = units.get(i);
            unit.charge(grid.isInField(unit.getX(), unit.getY()), stepSeconds);
            if (unit.isDormant())
            {
                assign(unit, Unit.NONE);
            }
            unit.move(stepSeconds);
            unit.setWorking(work(unit, stepSeconds));
        }
        for (int i = 0; i < workshops.length; i++)
        {
            if (isMaking(i) && workshops[i].work(stepSeconds))
            {
                release(i);
            }
        }
        breaker.update(stepSeconds);
        balance.measure(units, workshops, breaker);
        final int overloaded = balance.findOverload();
        if (overloaded != Balance.NONE)
        {
            trip(overloaded);
            balance.measure(units, workshops, breaker);
        }
    }

    /**
     * Arm again what an overload tripped, once it was in the dark for long enough: its components start one after the
     * other.
     * 
     * @return <code>true</code> if something is armed.
     */
    public boolean reset()
    {
        return breaker.reset();
    }

    /**
     * Order a unit to go to a place, or to the nearest free cell it can reach from there, and to leave its work. Only
     * a unit in a field of power obeys. The place can be out of the field: the unit goes there and is left without
     * control.
     * 
     * @param unit The rank of the unit.
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @return <code>true</code> if the unit obeys.
     */
    public boolean order(int unit, double x, double y)
    {
        final Unit ordered = units.get(unit);
        final boolean obeys = isObeying(ordered) && router.send(ordered, router.findFree(ordered, x, y));
        if (obeys)
        {
            assign(ordered, Unit.NONE);
        }
        return obeys;
    }

    /**
     * Check if a unit has work on a footprint: a Solderer on a component being soldered, a Smelter on copper.
     * 
     * @param unit The rank of the unit.
     * @param footprint The footprint.
     * @return <code>true</code> if it has.
     */
    public boolean hasWork(int unit, int footprint)
    {
        return hasWork(units.get(unit).getKind(), footprint);
    }

    /**
     * Order a unit to work on a footprint, which it goes to first. Only a unit in a field of power obeys.
     * 
     * @param unit The rank of the unit.
     * @param footprint The footprint.
     * @return <code>true</code> if the unit obeys.
     */
    public boolean work(int unit, int footprint)
    {
        final Unit ordered = units.get(unit);
        final boolean obeys = hasWork(unit, footprint)
                              && isObeying(ordered)
                              && router.send(ordered, router.findBeside(ordered, grid.getFootprint(footprint)));
        if (obeys)
        {
            assign(ordered, footprint);
        }
        return obeys;
    }

    /**
     * Check if the player can build a component on a footprint, its cost left aside: the footprint is empty and of the
     * size of the component, and a trace joins it to a powered component, or to a source for a Transformer.
     * 
     * @param footprint The footprint.
     * @param kind The component.
     * @return <code>true</code> if the player can.
     */
    public boolean isBuildable(int footprint, ComponentKind kind)
    {
        final boolean fits = grid.isEmpty(footprint) && grid.getFootprint(footprint).size() == kind.getSize();
        return fits
               && sites[footprint] == null
               && (kind == ComponentKind.TRANSFORMER ? grid.isSourced(footprint) : grid.isLinked(footprint));
    }

    /**
     * Check if the player can build something on a footprint, its cost left aside.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if the player can.
     */
    public boolean isBuildable(int footprint)
    {
        boolean buildable = false;
        for (int i = 0; i < COMPONENTS.length && !buildable; i++)
        {
            buildable = isBuildable(footprint, COMPONENTS[i]);
        }
        return buildable;
    }

    /**
     * Get what the player can order on a footprint, its cost left aside: the components an empty one takes, the units
     * a powered Microprocessor makes.
     * 
     * @param footprint The footprint.
     * @return The choices, none if there is nothing to order.
     */
    public List<Buildable> getChoices(int footprint)
    {
        final List<Buildable> choices = new ArrayList<>();
        for (final ComponentKind kind : COMPONENTS)
        {
            if (isBuildable(footprint, kind))
            {
                choices.add(kind);
            }
        }
        if (workshops[footprint] != null && grid.isPowered(footprint))
        {
            choices.addAll(List.of(UnitKind.values()));
        }
        return choices;
    }

    /**
     * Order a component: it is paid at once, and a Solderer goes to solder it.
     * 
     * @param unit The rank of the unit to send. If it is no Solderer that obeys, the nearest one without work goes.
     * @param footprint The footprint.
     * @param kind The component.
     * @return <code>true</code> if it is ordered, <code>false</code> if it cannot be built there, if the copper is
     *         missing or if no Solderer can go.
     */
    public boolean build(int unit, int footprint, ComponentKind kind)
    {
        boolean ordered = false;
        if (copper >= kind.getCost() && isBuildable(footprint, kind))
        {
            final int solderer = isSolderer(unit) ? unit : findIdleSolderer(footprint);
            sites[footprint] = new Site(kind);
            ordered = solderer != NONE && work(solderer, footprint);
            if (ordered)
            {
                copper -= kind.getCost();
            }
            else
            {
                sites[footprint] = null;
            }
        }
        return ordered;
    }

    /**
     * Order a unit to a Microprocessor: it is paid at once, and made after those ordered before.
     * 
     * @param footprint The footprint of the Microprocessor.
     * @param kind The unit.
     * @return <code>true</code> if it is ordered, <code>false</code> if the copper, the power or a place is missing.
     */
    public boolean make(int footprint, UnitKind kind)
    {
        final Workshop workshop = workshops[footprint];
        final boolean ordered = workshop != null
                                && grid.isPowered(footprint)
                                && workshop.getCount() < Workshop.CAPACITY
                                && copper >= kind.getCost();
        if (ordered)
        {
            copper -= kind.getCost();
            workshop.add(kind);
        }
        return ordered;
    }

    /**
     * Find the unit nearest to a place.
     * 
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @param reach How far a unit is still found, in cells.
     * @return The rank of the unit, {@link #NONE} if none.
     */
    public int findUnit(double x, double y, double reach)
    {
        int nearest = NONE;
        double best = reach * reach;
        for (int i = 0; i < units.size(); i++)
        {
            final double distance = getDistance(units.get(i), x, y);
            if (distance <= best)
            {
                best = distance;
                nearest = i;
            }
        }
        return nearest;
    }

    /**
     * Get the grid of power.
     * 
     * @return The grid.
     */
    public PowerGrid getGrid()
    {
        return grid;
    }

    /**
     * Get the number of units.
     * 
     * @return The count.
     */
    public int getUnitCount()
    {
        return units.size();
    }

    /**
     * Get a unit.
     * 
     * @param unit Its rank.
     * @return The unit.
     */
    public Unit getUnit(int unit)
    {
        return units.get(unit);
    }

    /**
     * Get the copper of the player.
     * 
     * @return The copper.
     */
    public int getCopper()
    {
        return copper;
    }

    /**
     * Get the copper left in the component of a footprint.
     * 
     * @param footprint The footprint.
     * @return The copper, 0 if none.
     */
    public int getDeposit(int footprint)
    {
        return deposits[footprint];
    }

    /**
     * Get the component being soldered on a footprint.
     * 
     * @param footprint The footprint.
     * @return The site, <code>null</code> if none.
     */
    public Site getSite(int footprint)
    {
        return sites[footprint];
    }

    /**
     * Get the workshop of a Microprocessor of the player.
     * 
     * @param footprint The footprint.
     * @return The workshop, <code>null</code> if the player has no Microprocessor there.
     */
    public Workshop getWorkshop(int footprint)
    {
        return workshops[footprint];
    }

    /**
     * Get the current the powered Transformers of the player give.
     * 
     * @return The current in milliamperes.
     */
    public int getSupply()
    {
        return balance.getSupply();
    }

    /**
     * Get the current the components and the units of the player draw from the grid.
     * 
     * @return The current in milliamperes.
     */
    public int getLoad()
    {
        return balance.getLoad();
    }

    /**
     * Get how near the grid is to an overload.
     * 
     * @return The load as a share of the supply, where the grid is the nearest to an overload.
     */
    public double getStress()
    {
        return balance.getStress();
    }

    /**
     * Get what tripped, and what starts again.
     * 
     * @return The breaker.
     */
    public Breaker getBreaker()
    {
        return breaker;
    }

    /**
     * Get the square of the distance of a unit to a place.
     * 
     * @param unit The unit.
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @return The square of the distance, in cells.
     */
    private static double getDistance(Unit unit, double x, double y)
    {
        final double dx = unit.getX() - x;
        final double dy = unit.getY() - y;
        return dx * dx + dy * dy;
    }

    /**
     * Add a unit.
     * 
     * @param kind The unit.
     * @param x Its cell, horizontally.
     * @param y Its cell, vertically.
     */
    private void add(UnitKind kind, int x, int y)
    {
        units.add(new Unit(kind, x, y, cells, grid.isInField(x + Router.CENTER, y + Router.CENTER)));
    }

    /**
     * Open the workshop of a footprint, if the player has a Microprocessor there.
     * 
     * @param footprint The footprint.
     */
    private void open(int footprint)
    {
        if (grid.getKind(footprint) == ComponentKind.MICROPROCESSOR)
        {
            workshops[footprint] = new Workshop();
        }
    }

    /**
     * Check if a unit is in a field of power now.
     * 
     * @param unit The unit.
     * @return <code>true</code> if it is.
     */
    private boolean isObeying(Unit unit)
    {
        return grid.isInField(unit.getX(), unit.getY());
    }

    /**
     * Check if a unit is a Solderer that obeys.
     * 
     * @param unit The rank of the unit, {@link #NONE} for none.
     * @return <code>true</code> if it is one.
     */
    private boolean isSolderer(int unit)
    {
        return unit != NONE && units.get(unit).getKind() == UnitKind.SOLDERER && isObeying(units.get(unit));
    }

    /**
     * Find the Solderer nearest to a footprint among those that obey and have no work, one that stands before one that
     * moves.
     * 
     * @param footprint The footprint.
     * @return The rank of the unit, {@link #NONE} if none.
     */
    private int findIdleSolderer(int footprint)
    {
        int nearest = NONE;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < units.size(); i++)
        {
            final Unit unit = units.get(i);
            if (isSolderer(i) && unit.getTarget() == Unit.NONE)
            {
                final double distance = getDistance(unit, grid.getX(footprint), grid.getY(footprint))
                                        + (unit.isMoving() ? cells * cells : 0.0);
                if (distance < best)
                {
                    best = distance;
                    nearest = i;
                }
            }
        }
        return nearest;
    }

    /**
     * Check if a kind of unit has work on a footprint.
     * 
     * @param kind The unit.
     * @param footprint The footprint.
     * @return <code>true</code> if it has.
     */
    private boolean hasWork(UnitKind kind, int footprint)
    {
        return kind == UnitKind.SOLDERER ? sites[footprint] != null : deposits[footprint] > 0;
    }

    /**
     * Give a unit its work. A component no work was done on, and that no unit goes to any more, is given up and its
     * copper given back.
     * 
     * @param unit The unit.
     * @param footprint The footprint, {@link Unit#NONE} for none.
     */
    private void assign(Unit unit, int footprint)
    {
        final int left = unit.getTarget();
        unit.setTarget(footprint);
        if (left != Unit.NONE && sites[left] != null && sites[left].getProgress() <= 0.0)
        {
            boolean wanted = false;
            for (int i = 0; i < units.size() && !wanted; i++)
            {
                wanted = units.get(i).getTarget() == left;
            }
            if (!wanted)
            {
                copper += sites[left].getKind().getCost();
                sites[left] = null;
            }
        }
    }

    /**
     * Work with a unit for one step, once it is beside its footprint.
     * 
     * @param unit The unit.
     * @param stepSeconds The duration of the step, in seconds.
     * @return <code>true</code> if it works.
     */
    private boolean work(Unit unit, double stepSeconds)
    {
        final int footprint = unit.getTarget();
        final boolean arrived = footprint != Unit.NONE && !unit.isMoving();
        final boolean ready = arrived
                              && hasWork(unit.getKind(), footprint)
                              && grid.getFootprint(footprint).contains(unit.getX(), unit.getY(), BESIDE);
        final boolean solders = unit.getKind() == UnitKind.SOLDERER;
        final boolean works = ready && (solders || unit.isControlled());
        if (arrived && !ready)
        {
            assign(unit, Unit.NONE);
        }
        if (works)
        {
            unit.face(grid.getX(footprint), grid.getY(footprint));
            if (solders)
            {
                solder(footprint, stepSeconds);
            }
            else
            {
                extract(unit, footprint, stepSeconds);
            }
        }
        return works;
    }

    /**
     * Trip a section. Its Microprocessors forget the units they had to make, whose copper is given back, so that they
     * do not trip it again as soon as they start.
     * 
     * @param section The section.
     */
    private void trip(int section)
    {
        for (int i = 0; i < workshops.length; i++)
        {
            if (workshops[i] != null && grid.getSection(i) == section)
            {
                copper += workshops[i].clear();
            }
        }
        breaker.trip(section);
    }

    /**
     * Solder a component for one step.
     * 
     * @param footprint Its footprint.
     * @param stepSeconds The duration of the step, in seconds.
     */
    private void solder(int footprint, double stepSeconds)
    {
        final Site site = sites[footprint];
        if (site.work(stepSeconds))
        {
            sites[footprint] = null;
            grid.place(footprint, site.getKind());
            breaker.add(footprint);
            open(footprint);
        }
    }

    /**
     * Extract copper for one step.
     * 
     * @param unit The unit.
     * @param footprint The footprint.
     * @param stepSeconds The duration of the step, in seconds.
     */
    private void extract(Unit unit, int footprint, double stepSeconds)
    {
        if (unit.beat(stepSeconds, EXTRACT_TIME))
        {
            final int extracted = Math.min(EXTRACTED, deposits[footprint]);
            deposits[footprint] -= extracted;
            copper += extracted;
        }
    }

    /**
     * Check if a footprint holds a Microprocessor of the player that makes a unit: it has one to make, and power.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if it does.
     */
    private boolean isMaking(int footprint)
    {
        return workshops[footprint] != null && workshops[footprint].getCount() > 0 && grid.isPowered(footprint);
    }

    /**
     * Let the unit a workshop has made come out, or wait while there is no place around it.
     * 
     * @param footprint The footprint of the workshop.
     */
    private void release(int footprint)
    {
        final int cell = router.findExit(grid.getFootprint(footprint), grid);
        if (cell != Router.NONE)
        {
            add(workshops[footprint].getCurrent(), router.getX(cell), router.getY(cell));
            workshops[footprint].next();
        }
    }
}
