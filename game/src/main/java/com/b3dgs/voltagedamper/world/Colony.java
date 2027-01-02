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

import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.Buildable;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;
import com.b3dgs.voltagedamper.roster.Upgrade;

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
    /** What is added to it for a unit that found its work by itself, for all the others to go first. */
    private static final double BUSY = 1.0E12;
    /** The components a player builds. */
    private static final ComponentKind[] COMPONENTS = ComponentKind.values();
    /** What a coil leaves of the damage of an arc: all but one part in this. */
    private static final int SHIELD = 3;
    /** How far a short circuit goes from a component to another one, in cells. */
    private static final double SHORT = 4.0;
    /** What a short circuit does: the damage of the arc over this. */
    private static final int SPREAD = 2;
    /** The heat of an overload, in degrees on each cell of what it trips. */
    private static final double TRIP_HEAT = 25.0;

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
    /** What the components make. */
    private final Industry industry;
    /** The time before each spark gap of the player can arc again, in seconds. */
    private final double[] cooldowns;
    /** How many times its current the component of each footprint draws, 0 for what has nothing to do. */
    private final int[] factors;
    /** What the thermopile of each footprint gives, in milliamperes. */
    private final int[] gains;
    /** What the capacitors hold. */
    private final Reserves reserves;
    /** <code>true</code> once the player has extracted copper. */
    private boolean miner;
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
        industry = new Industry(grid);
        cooldowns = new double[grid.size()];
        factors = new int[grid.size()];
        gains = new int[grid.size()];
        reserves = new Reserves(grid, balance);
    }

    /**
     * Advance what the components do by one fixed step: the units made, the defenses, the overloads.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    void update(double stepSeconds)
    {
        for (int i = 0; i < cooldowns.length; i++)
        {
            cooldowns[i] = Math.max(0.0, cooldowns[i] - stepSeconds);
            if (industry.work(i, stepSeconds))
            {
                release(i);
            }
        }
        industry.update(stepSeconds);
        breaker.update(stepSeconds);
        measure();
        reserves.update(stepSeconds);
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
        for (int i = 0; i < factors.length; i++)
        {
            final boolean calm = grid.getKind(i) == ComponentKind.SPARK_GAP && cooldowns[i] <= 0.0;
            factors[i] = calm ? 0 : industry.getFactor(i);
        }
        balance.measure(terrain.getUnits(), factors, gains, breaker);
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
            ordered.setOrdered(true);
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
        final PowerGrid covered = ordered.getKind() == UnitKind.SMELTER ? grid : null;
        final boolean obeys = hasWork(ordered, target)
                              && isObeying(ordered)
                              && terrain.send(ordered, target, BESIDE, covered);
        if (obeys)
        {
            assign(ordered, target);
            ordered.setOrdered(true);
        }
        return obeys;
    }

    /**
     * Check if the player can extract copper from the component of a footprint: some is left, and a Smelter can stand
     * beside it in a field of power.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if the player can.
     */
    public boolean isMinable(int footprint)
    {
        return terrain.getDeposit(footprint) > 0
               && terrain.getRouter().isCovered(grid.getFootprint(footprint), grid);
    }

    /**
     * Send a Smelter to extract the copper of the component of a footprint.
     * 
     * @param unit The rank of the unit to send. If it is no Smelter that obeys, or if it is at this copper already, the
     *            nearest one without work goes, or else the nearest one whose work is not an order.
     * @param footprint The footprint.
     * @return The rank of the Smelter that goes, {@link World#NONE} if the copper is out of the field, or if no Smelter
     *         can go.
     */
    public int extract(int unit, int footprint)
    {
        final boolean there = isWorker(unit, UnitKind.SMELTER) && getUnit(unit).getTarget() == footprint;
        final int smelter = findWorker(UnitKind.SMELTER, there ? World.NONE : unit, footprint);
        final boolean sent = smelter != World.NONE && isMinable(footprint) && work(smelter, footprint);
        return sent ? smelter : World.NONE;
    }

    /**
     * Get the copper the Smelters of the player extract.
     * 
     * @return The copper per second, 0 if none works on copper.
     */
    public int getIncome()
    {
        int smelters = 0;
        final List<Unit> units = terrain.getUnits();
        for (int i = 0; i < units.size(); i++)
        {
            final Unit unit = units.get(i);
            final boolean extracts = unit.getKind() == UnitKind.SMELTER && !Target.isUnit(unit.getTarget());
            if (unit.getSide() == side && unit.isWorking() && extracts)
            {
                smelters++;
            }
        }
        return (int) Math.round(smelters * World.EXTRACTED / World.EXTRACT_TIME);
    }

    /**
     * Check if the player has extracted copper in this match.
     * 
     * @return <code>true</code> if it has.
     */
    public boolean isMiner()
    {
        return miner;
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
        industry.addChoices(footprint, choices);
        return choices;
    }

    /**
     * Check if the player has an upgrade.
     * 
     * @param upgrade The upgrade.
     * @return <code>true</code> if it was researched.
     */
    public boolean hasUpgrade(Upgrade upgrade)
    {
        return industry.hasUpgrade(upgrade);
    }

    /**
     * Overclock a component that makes something: it works faster for a time, and draws as many times more.
     * 
     * @param footprint Its footprint.
     * @return <code>true</code> if it starts, <code>false</code> if it has nothing to make or no power, or if its last
     *         overclock is too near.
     */
    public boolean overclock(int footprint)
    {
        return industry.overclock(footprint);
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
            final int solderer = findWorker(UnitKind.SOLDERER, unit, footprint);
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
     * Order a unit to a Microprocessor, or an upgrade to a Chipset: it is paid at once, and made after those ordered
     * before.
     * 
     * @param footprint The footprint of the component.
     * @param kind The unit or the upgrade.
     * @return <code>true</code> if it is ordered, <code>false</code> if the copper, the power or a place is missing,
     *         or if the component does not make it.
     */
    public boolean make(int footprint, Buildable kind)
    {
        final boolean ordered = copper >= kind.getCost() && industry.add(footprint, kind);
        if (ordered)
        {
            copper -= kind.getCost();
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
     * Get the workshop of a Microprocessor or of a Chipset of the player.
     * 
     * @param footprint The footprint.
     * @return The workshop, <code>null</code> if the player has none there.
     */
    public Workshop getWorkshop(int footprint)
    {
        return industry.getWorkshop(footprint);
    }

    /**
     * Get the current the powered Transformers and the thermopiles of the player give.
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
     * Get what the capacitors of the player hold.
     * 
     * @return The reserves.
     */
    public Reserves getReserves()
    {
        return reserves;
    }

    /**
     * Get what the player overclocks.
     * 
     * @return The overclocks.
     */
    public Overclock getOverclock()
    {
        return industry.getOverclock();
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
    boolean isObeying(Unit unit)
    {
        return !unit.isLost() && grid.isInField(unit.getX(), unit.getY());
    }

    /**
     * Check if a unit is one of the player, of a kind, that obeys.
     * 
     * @param unit The rank of the unit, {@link World#NONE} for none.
     * @param kind The kind.
     * @return <code>true</code> if it is one.
     */
    private boolean isWorker(int unit, UnitKind kind)
    {
        final Unit found = unit == World.NONE ? null : terrain.getUnits().get(unit);
        final boolean own = found != null && found.getSide() == side;
        return own && found.getKind() == kind && isObeying(found);
    }

    /**
     * Find the unit of a kind to send to a footprint: the one of the player's choice, or else the nearest among those
     * that obey and have no work, one that stands before one that moves. A unit that found its work by itself goes when
     * no other can.
     * 
     * @param kind The kind.
     * @param wanted The rank of the unit to send, if it is one of the kind that obeys.
     * @param footprint The footprint.
     * @return The rank of the unit, {@link World#NONE} if none.
     */
    int findWorker(UnitKind kind, int wanted, int footprint)
    {
        int nearest = isWorker(wanted, kind) ? wanted : World.NONE;
        final List<Unit> units = terrain.getUnits();
        double best = nearest == World.NONE ? Double.MAX_VALUE : 0.0;
        for (int i = 0; i < units.size(); i++)
        {
            final Unit unit = units.get(i);
            if (isWorker(i, kind) && isFree(unit, footprint))
            {
                final double distance = unit.getSquare(grid.getX(footprint), grid.getY(footprint))
                                        + (unit.isMoving() ? FAR : 0.0)
                                        + (unit.getTarget() == Target.NONE ? 0.0 : BUSY);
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
     * Check if a unit can leave what it does for a footprint: it has no work, or found by itself another one.
     * 
     * @param unit The unit.
     * @param footprint The footprint.
     * @return <code>true</code> if it can.
     */
    private static boolean isFree(Unit unit, int footprint)
    {
        return unit.getTarget() == Target.NONE || !unit.isOrdered() && unit.getTarget() != footprint;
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
     * Win copper that was extracted.
     * 
     * @param won The copper.
     */
    void collect(int won)
    {
        miner = true;
        earn(won);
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
        industry.open(footprint);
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
        reserves.forget(footprint);
        industry.close(footprint);
        cooldowns[footprint] = 0.0;
    }

    /**
     * Get the heat a powered component of the player gives: the one of its current, which follows its square.
     * 
     * @param footprint Its footprint.
     * @param kind What it is.
     * @return The heat in degrees times cells per second.
     */
    double getHeat(int footprint, ComponentKind kind)
    {
        final double effort = balance.getEffort(footprint, kind);
        return kind.getHeat() * effort * effort;
    }

    /**
     * Note what the thermopile of a footprint gives.
     * 
     * @param footprint The footprint.
     * @param gain The current in milliamperes, 0 without a thermopile that works.
     */
    void setGain(int footprint, int gain)
    {
        gains[footprint] = gain;
    }

    /**
     * Get what an arc of the enemy does at a place, where a powered coil of the player can weaken it.
     * 
     * @param x The horizontal place, in cells.
     * @param y The vertical place, in cells.
     * @param damage The damage of the arc.
     * @return The damage done.
     */
    int shield(double x, double y, int damage)
    {
        return grid.isNear(x, y, ComponentKind.COIL) ? damage - damage / SHIELD : damage;
    }

    /**
     * Damage a component of the player with an arc. Where the board is humid, the arc goes on to the other components
     * of the player in the same water, unless a powered resistor is near.
     * 
     * @param struck The footprint of the component.
     * @param damage The damage.
     */
    void strike(int struck, int damage)
    {
        final double x = grid.getX(struck);
        final double y = grid.getY(struck);
        breaker.hurt(struck, damage);
        if (grid.isDamp(struck) && !grid.isNear(x, y, ComponentKind.RESISTOR))
        {
            for (int i = 0; i < grid.size(); i++)
            {
                final boolean near = grid.getFootprint(i).getDistance(x, y) <= SHORT;
                if (i != struck && near && grid.isDamp(i) && grid.getKind(i) != null)
                {
                    breaker.hurt(i, damage / SPREAD);
                }
            }
        }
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
     * Trip a section, which warms it. Its Microprocessors forget the units they had to make, and its Chipsets what they
     * researched, whose copper is given back, so that they do not trip it again as soon as they start.
     * 
     * @param section The section.
     */
    private void trip(int section)
    {
        for (int i = 0; i < grid.size(); i++)
        {
            if (grid.getSection(i) == section && grid.getKind(i) != null)
            {
                final Footprint footprint = grid.getFootprint(i);
                final double heat = TRIP_HEAT * footprint.width() * footprint.height();
                terrain.getClimate().warm(footprint, 0, heat);
                copper += industry.clear(i);
            }
        }
        breaker.trip(section);
    }

    /**
     * Keep the upgrade a workshop has researched, or let the unit it has made come out and wait while there is no place
     * around it.
     * 
     * @param footprint The footprint of the workshop.
     */
    private void release(int footprint)
    {
        final Workshop workshop = industry.getWorkshop(footprint);
        if (workshop.getCurrent() instanceof final Upgrade upgrade)
        {
            industry.keep(upgrade);
            workshop.next();
        }
        else
        {
            final Router router = terrain.getRouter();
            final int cell = router.findExit(grid.getFootprint(footprint), grid);
            if (cell != Router.NONE)
            {
                add((UnitKind) workshop.getCurrent(), router.getX(cell), router.getY(cell));
                workshop.next();
            }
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
