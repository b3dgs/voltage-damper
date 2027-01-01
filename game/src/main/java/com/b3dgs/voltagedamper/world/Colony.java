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

import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.Buildable;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;

/**
 * What a player has in a match, and the orders it gives: its grid of power, its copper, and what its units build, make
 * and fight. The two players have the same orders, whoever gives them. What is counted, copper and milliamperes, is
 * whole.
 */
public final class Colony
{
    /** The copper of a player at the start. */
    public static final int START_COPPER = 300;
    /** How far from what it works on a unit stands, in cells. */
    static final double BESIDE = 1.0;
    /** What is added to the square of the distance of a Solderer that moves, for one that stands to go first. */
    private static final double FAR = 1.0E9;
    /** The components a player builds. */
    private static final ComponentKind[] COMPONENTS = ComponentKind.values();

    /** The player. */
    private final Side side;
    /** What both players share. */
    private final Terrain terrain;
    /** The grid of power. */
    private final PowerGrid grid;
    /** The current given and drawn. */
    private final Balance balance;
    /** What tripped, and what starts again. */
    private final Breaker breaker;
    /** The workshop of each Microprocessor of the player, <code>null</code> elsewhere. */
    private final Workshop[] workshops;
    /** The time before each spark gap of the player can arc again, in seconds. */
    private final double[] cooldowns;
    /** What has nothing to do on each footprint, and draws nothing. */
    private final boolean[] idle;
    /** The copper of the player. */
    private int copper = START_COPPER;

    /**
     * Create what a player has at the start.
     * 
     * @param side The player.
     * @param terrain What both players share.
     */
    Colony(Side side, Terrain terrain)
    {
        super();
        this.side = side;
        this.terrain = terrain;
        grid = new PowerGrid(terrain.getLayout(), side);
        balance = new Balance(side, grid);
        breaker = new Breaker(grid);
        workshops = new Workshop[grid.size()];
        cooldowns = new double[grid.size()];
        idle = new boolean[grid.size()];
        for (int i = 0; i < workshops.length; i++)
        {
            open(i);
        }
    }

    /**
     * Advance what the components do by one fixed step: the units made, the defenses, the overloads.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    void update(double stepSeconds)
    {
        for (int i = 0; i < workshops.length; i++)
        {
            cooldowns[i] = Math.max(0.0, cooldowns[i] - stepSeconds);
            if (isMaking(i) && workshops[i].work(stepSeconds))
            {
                release(i);
            }
        }
        breaker.update(stepSeconds);
        measure();
        final int overloaded = balance.findOverload();
        if (overloaded != Balance.NONE)
        {
            trip(overloaded);
            measure();
        }
    }

    /**
     * Measure the current given and drawn.
     */
    void measure()
    {
        for (int i = 0; i < idle.length; i++)
        {
            idle[i] = workshops[i] != null && workshops[i].getCount() == 0
                      || grid.getKind(i) == ComponentKind.SPARK_GAP && cooldowns[i] <= 0.0;
        }
        balance.measure(terrain.getUnits(), idle, breaker);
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
     * Order a unit to go to a place, or to the nearest free cell it can reach from there, and to leave its work or its
     * fight. Only a unit in a field of power obeys. The place can be out of the field: the unit goes there and is left
     * without control.
     * 
     * @param unit The rank of the unit.
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @return <code>true</code> if the unit obeys.
     */
    public boolean order(int unit, double x, double y)
    {
        final Unit ordered = getUnit(unit);
        final Router router = terrain.getRouter();
        final boolean obeys = isObeying(ordered) && router.send(ordered, router.findFree(ordered, x, y));
        if (obeys)
        {
            assign(ordered, Target.NONE);
        }
        return obeys;
    }

    /**
     * Order a unit that fights to go for an enemy until it is lost. Only a unit in a field of power obeys, and goes on
     * with the order once out of it.
     * 
     * @param unit The rank of the unit.
     * @param target The {@link Target}: a unit or a component of the enemy.
     * @return <code>true</code> if the unit obeys.
     */
    public boolean attack(int unit, int target)
    {
        final Unit ordered = getUnit(unit);
        final boolean obeys = ordered.getFight() != null
                              && isObeying(ordered)
                              && terrain.isStanding(target, side.getOther());
        if (obeys)
        {
            ordered.getFight().order(target);
        }
        return obeys;
    }

    /**
     * Check if a unit has work on a target: a Solderer on a component of the player being soldered, a Smelter on copper
     * or on a dormant unit of the enemy.
     * 
     * @param unit The rank of the unit.
     * @param target The {@link Target}.
     * @return <code>true</code> if it has.
     */
    public boolean hasWork(int unit, int target)
    {
        return hasWork(getUnit(unit), target);
    }

    /**
     * Order a unit to work on a target, which it goes to first. Only a unit in a field of power obeys.
     * 
     * @param unit The rank of the unit.
     * @param target The {@link Target}.
     * @return <code>true</code> if the unit obeys.
     */
    public boolean work(int unit, int target)
    {
        final Unit ordered = getUnit(unit);
        final boolean obeys = hasWork(ordered, target) && isObeying(ordered) && terrain.send(ordered, target, BESIDE);
        if (obeys)
        {
            assign(ordered, target);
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
               && terrain.getSite(footprint) == null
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
            terrain.setSite(footprint, new Site(side, kind));
            ordered = solderer != World.NONE && work(solderer, footprint);
            if (ordered)
            {
                copper -= kind.getCost();
            }
            else
            {
                terrain.setSite(footprint, null);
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
     * Get the player.
     * 
     * @return The side.
     */
    public Side getSide()
    {
        return side;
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
     * Get the copper of the player.
     * 
     * @return The copper.
     */
    public int getCopper()
    {
        return copper;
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
     * Get a unit of the player.
     * 
     * @param unit Its rank.
     * @return The unit.
     * @throws IllegalArgumentException If it is a unit of the other player.
     */
    private Unit getUnit(int unit)
    {
        final Unit found = terrain.getUnits().get(unit);
        if (found.getSide() != side)
        {
            throw new IllegalArgumentException("Not a unit of " + side + ": " + unit);
        }
        return found;
    }

    /**
     * Check if a unit is in a field of power now, and obeys.
     * 
     * @param unit The unit.
     * @return <code>true</code> if it does.
     */
    private boolean isObeying(Unit unit)
    {
        return !unit.isLost() && grid.isInField(unit.getX(), unit.getY());
    }

    /**
     * Check if a unit is a Solderer of the player that obeys.
     * 
     * @param unit The rank of the unit, {@link World#NONE} for none.
     * @return <code>true</code> if it is one.
     */
    private boolean isSolderer(int unit)
    {
        final Unit found = unit == World.NONE ? null : terrain.getUnits().get(unit);
        return found != null && found.getSide() == side && found.getKind() == UnitKind.SOLDERER && isObeying(found);
    }

    /**
     * Find the Solderer nearest to a footprint among those that obey and have no work, one that stands before one that
     * moves.
     * 
     * @param footprint The footprint.
     * @return The rank of the unit, {@link World#NONE} if none.
     */
    private int findIdleSolderer(int footprint)
    {
        int nearest = World.NONE;
        final List<Unit> units = terrain.getUnits();
        double best = Double.MAX_VALUE;
        for (int i = 0; i < units.size(); i++)
        {
            final Unit unit = units.get(i);
            if (isSolderer(i) && unit.getTarget() == Unit.NONE)
            {
                final double distance = unit.getSquare(grid.getX(footprint), grid.getY(footprint))
                                        + (unit.isMoving() ? FAR : 0.0);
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
     * Check if a unit has work on a target.
     * 
     * @param unit The unit.
     * @param target The target.
     * @return <code>true</code> if it has.
     */
    boolean hasWork(Unit unit, int target)
    {
        final boolean works;
        if (unit.getKind() == UnitKind.SMELTER)
        {
            works = Target.isUnit(target) ? terrain.isMeltable(target, side.getOther())
                                          : terrain.getDeposit(target) > 0;
        }
        else
        {
            final boolean solders = unit.getKind() == UnitKind.SOLDERER && !Target.isUnit(target);
            final Site site = solders ? terrain.getSite(target) : null;
            works = site != null && site.getSide() == side;
        }
        return works;
    }

    /**
     * Give a unit its work, and make it leave its fight. A component no work was done on, and that no unit goes to any
     * more, is given up and its copper given back.
     * 
     * @param unit The unit.
     * @param target The target, {@link Target#NONE} for none.
     */
    void assign(Unit unit, int target)
    {
        final int left = unit.getTarget();
        unit.setTarget(target);
        if (unit.getFight() != null)
        {
            unit.getFight().stop();
        }
        final Site site = left > Target.NONE ? terrain.getSite(left) : null;
        if (site != null && site.getProgress() <= 0.0 && !isWanted(left))
        {
            copper += site.getKind().getCost();
            terrain.setSite(left, null);
        }
    }

    /**
     * Check if a unit goes to a component being soldered.
     * 
     * @param footprint Its footprint.
     * @return <code>true</code> if one does.
     */
    private boolean isWanted(int footprint)
    {
        boolean wanted = false;
        final List<Unit> units = terrain.getUnits();
        for (int i = 0; i < units.size() && !wanted; i++)
        {
            final Unit unit = units.get(i);
            wanted = unit.getSide() == side && unit.getKind() == UnitKind.SOLDERER && unit.getTarget() == footprint;
        }
        return wanted;
    }

    /**
     * Win copper.
     * 
     * @param won The copper.
     */
    void earn(int won)
    {
        copper += won;
    }

    /**
     * Put a component of the player that was just soldered on its footprint.
     * 
     * @param footprint The footprint.
     * @param kind The component.
     */
    void place(int footprint, ComponentKind kind)
    {
        grid.place(footprint, kind);
        breaker.add(footprint);
        open(footprint);
    }

    /**
     * Lose a component of the player, with the units it had to make.
     * 
     * @param footprint Its footprint.
     */
    void lose(int footprint)
    {
        grid.remove(footprint);
        breaker.forget(footprint);
        workshops[footprint] = null;
        cooldowns[footprint] = 0.0;
    }

    /**
     * Check if a spark gap of the player can arc: it has power, and its last arc is over.
     * 
     * @param footprint Its footprint.
     * @return <code>true</code> if it can.
     */
    boolean isReady(int footprint)
    {
        return grid.getKind(footprint) == ComponentKind.SPARK_GAP
               && grid.isPowered(footprint)
               && cooldowns[footprint] <= 0.0;
    }

    /**
     * Note an arc of a spark gap.
     * 
     * @param footprint Its footprint.
     */
    void arc(int footprint)
    {
        cooldowns[footprint] = ComponentKind.SPARK_GAP.getWeapon().period();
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
        final Router router = terrain.getRouter();
        final int cell = router.findExit(grid.getFootprint(footprint), grid);
        if (cell != Router.NONE)
        {
            add(workshops[footprint].getCurrent(), router.getX(cell), router.getY(cell));
            workshops[footprint].next();
        }
    }

    /**
     * Add a unit of the player.
     * 
     * @param kind The unit.
     * @param x Its cell, horizontally.
     * @param y Its cell, vertically.
     */
    void add(UnitKind kind, int x, int y)
    {
        final boolean controlled = grid.isInField(x + Router.CENTER, y + Router.CENTER);
        terrain.getUnits().add(new Unit(kind, side, x, y, terrain.getCells(), controlled));
    }
}
