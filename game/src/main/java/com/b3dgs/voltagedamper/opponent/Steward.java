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
package com.b3dgs.voltagedamper.opponent;

import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;
import com.b3dgs.voltagedamper.roster.Upgrade;
import com.b3dgs.voltagedamper.world.Colony;
import com.b3dgs.voltagedamper.world.Target;
import com.b3dgs.voltagedamper.world.Unit;
import com.b3dgs.voltagedamper.world.World;

/**
 * The economy of the computer: it resets what tripped, sends the Smelters to the copper, builds a Microprocessor,
 * relays to more copper and spark gaps, and makes units as long as they do not bring an overload.
 */
final class Steward
{
    /** The Smelters it wants on each chip. */
    private static final int SMELTERS = 2;
    /** The Solderers it wants. */
    private static final int SOLDERERS = 2;
    /** The chips it wants in its field. */
    private static final int CHIPS = 2;
    /** The spark gaps it wants. */
    private static final int DEFENSES = 2;
    /** The units that fight it has before it builds anything else than the Microprocessor. */
    private static final int ESCORT = 3;
    /** The dormant units out of the field worth a relay. */
    private static final int STRANDED = 2;
    /** The share of the supply all it has can draw at once: everything never works at the same time. */
    private static final double PEAK = 1.1;
    /** One unit that fights from afar for this many that fight. */
    private static final int MIX = 3;
    /** The distance from its Transformer to its spark gaps: nearer, the place is for a thermopile. In cells. */
    private static final double FRONT = 8.0;
    /** The copper it has before it builds a Chipset: it keeps the price of some units. */
    private static final int RICH = 1_400;

    /** What it knows. */
    private final Survey survey;
    /** The match. */
    private final World world;
    /** What it has. */
    private final Colony colony;
    /** The number of units that fight it ordered. */
    private int ordered;
    /** <code>true</code> if the grid cannot feed one more unit. */
    private boolean full;

    /**
     * Create the economy.
     * 
     * @param survey What the computer knows.
     */
    Steward(Survey survey)
    {
        super();
        this.survey = survey;
        world = survey.getWorld();
        colony = survey.getColony();
    }

    /**
     * Give the orders of one thought.
     */
    void think()
    {
        colony.reset();
        for (int i = 0; i < world.getUnitCount(); i++)
        {
            final Unit unit = world.getUnit(i);
            if (unit.getFight() == null && survey.isFree(unit))
            {
                employ(i, unit);
            }
        }
        build();
        make();
    }

    /**
     * Check if no more units come: the grid cannot feed them, or there is no copper left to pay them.
     * 
     * @return <code>true</code> if none come.
     */
    boolean isStuck()
    {
        final boolean maker = survey.find(survey.getSide(), ComponentKind.MICROPROCESSOR) != PowerGrid.NONE;
        final int cost = maker ? choose().getCost() : ComponentKind.MICROPROCESSOR.getCost();
        final boolean earns = survey.countCopper() > 0 && survey.count(UnitKind.SMELTER) > 0;
        return full || !earns && colony.getCopper() < cost;
    }

    /**
     * Give work to a unit that has none: to a Smelter a dormant enemy in the field, or the nearest copper there, to a
     * Solderer what was left unfinished.
     * 
     * @param rank The rank of the unit.
     * @param unit The unit.
     */
    private void employ(int rank, Unit unit)
    {
        final PowerGrid grid = colony.getGrid();
        int best = Target.NONE;
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < grid.size(); i++)
        {
            final double distance = Survey.getSquare(unit.getX(), unit.getY(), grid.getX(i), grid.getY(i));
            final boolean safe = unit.getKind() == UnitKind.SOLDERER || survey.isBesideField(i);
            if (distance < nearest && colony.hasWork(rank, i) && safe)
            {
                nearest = distance;
                best = i;
            }
        }
        if (unit.getKind() == UnitKind.SMELTER && findPrey(unit) != World.NONE)
        {
            best = Target.ofUnit(findPrey(unit));
        }
        if (best != Target.NONE)
        {
            colony.work(rank, best);
        }
    }

    /**
     * Find the dormant enemy nearest to a Smelter in the field.
     * 
     * @param unit The Smelter.
     * @return The rank of the enemy, {@link World#NONE} if none.
     */
    private int findPrey(Unit unit)
    {
        int found = World.NONE;
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < world.getUnitCount(); i++)
        {
            final Unit prey = world.getUnit(i);
            final double distance = Survey.getSquare(unit.getX(), unit.getY(), prey.getX(), prey.getY());
            final boolean enemy = prey.getSide() != unit.getSide() && !prey.isLost() && prey.isDormant();
            if (enemy && distance < nearest && colony.getGrid().isInField(prey.getX(), prey.getY()))
            {
                nearest = distance;
                found = i;
            }
        }
        return found;
    }

    /**
     * Build what is missing, the first thing first: nothing else is paid before the Microprocessor.
     */
    private void build()
    {
        final boolean escorted = countFighters() >= ESCORT;
        final int source = survey.findSource();
        if (survey.count(ComponentKind.MICROPROCESSOR) == 0)
        {
            build(ComponentKind.MICROPROCESSOR, survey.findPlace(ComponentKind.MICROPROCESSOR, 0.0));
        }
        else if (full && (source != PowerGrid.NONE || survey.count(ComponentKind.THERMOPILE) == 0))
        {
            feed(source);
        }
        else if (survey.countCopper() == 0 || escorted && isNarrow())
        {
            build(ComponentKind.RELAY, survey.findExpansion());
        }
        else if (escorted && survey.count(ComponentKind.SPARK_GAP) < DEFENSES)
        {
            build(ComponentKind.SPARK_GAP, survey.findPlace(ComponentKind.SPARK_GAP, FRONT));
        }
        else
        {
            research();
        }
    }

    /**
     * Build what gives more current: a Transformer on a free source, a Thermopile without any.
     * 
     * @param source The footprint joined to the source, {@link PowerGrid#NONE} for none.
     */
    private void feed(int source)
    {
        if (source == PowerGrid.NONE)
        {
            build(ComponentKind.THERMOPILE, survey.findPlace(ComponentKind.THERMOPILE, 0.0));
        }
        else
        {
            build(ComponentKind.TRANSFORMER, source);
        }
    }

    /**
     * Build a Chipset, once there is more copper than the units take.
     */
    private void research()
    {
        if (colony.getCopper() >= RICH && survey.count(ComponentKind.CHIPSET) == 0)
        {
            build(ComponentKind.CHIPSET, survey.findPlace(ComponentKind.CHIPSET, 0.0));
        }
    }

    /**
     * Check if the field is too small: too little copper in it, or too many dormant units out of it.
     * 
     * @return <code>true</code> if it is.
     */
    private boolean isNarrow()
    {
        return survey.countCopper() < CHIPS || survey.countStranded() >= STRANDED;
    }

    /**
     * Build a component with the nearest Solderer that has no work.
     * 
     * @param kind The component.
     * @param footprint The footprint, {@link PowerGrid#NONE} for none.
     */
    private void build(ComponentKind kind, int footprint)
    {
        if (footprint != PowerGrid.NONE)
        {
            colony.build(World.NONE, footprint, kind);
        }
    }

    /**
     * Order a unit to each idle Microprocessor, if the grid can feed it with what it has, and its upgrade to a
     * Chipset.
     */
    private void make()
    {
        final PowerGrid grid = colony.getGrid();
        for (int i = 0; i < grid.size(); i++)
        {
            if (grid.getKind(i) == ComponentKind.MICROPROCESSOR && colony.getWorkshop(i).getCount() == 0)
            {
                make(i);
            }
            else if (grid.getKind(i) == ComponentKind.CHIPSET)
            {
                colony.make(i, Upgrade.PHOTOCELLS);
            }
        }
    }

    /**
     * Order a unit to an idle Microprocessor, if the grid can feed it with what it has.
     * 
     * @param maker The Microprocessor.
     */
    private void make(int maker)
    {
        final UnitKind kind = choose();
        full = survey.getPeak() + kind.getDraw() > colony.getSupply() * PEAK;
        if (!full && colony.make(maker, kind) && kind.getWeapon() != null)
        {
            ordered++;
        }
    }

    /**
     * Choose the next unit to make.
     * 
     * @return The unit.
     */
    private UnitKind choose()
    {
        final int smelters = survey.count(UnitKind.SMELTER);
        final UnitKind kind;
        if (smelters < SMELTERS * survey.countCopper() && smelters <= countFighters() + 1)
        {
            kind = UnitKind.SMELTER;
        }
        else if (survey.count(UnitKind.SOLDERER) < SOLDERERS)
        {
            kind = UnitKind.SOLDERER;
        }
        else
        {
            kind = ordered % MIX == MIX - 1 ? UnitKind.ARC_CASTER : UnitKind.STATIC;
        }
        return kind;
    }

    /**
     * Count the units that fight.
     * 
     * @return The count.
     */
    private int countFighters()
    {
        return survey.count(UnitKind.STATIC) + survey.count(UnitKind.ARC_CASTER);
    }
}
