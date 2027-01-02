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

import java.util.List;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.power.Layout;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.Weapon;

/**
 * The fights: the units that fight and the spark gaps arc at what is in their range, moving or not, the units go for
 * the enemy they are ordered to, or for one that comes near the place they guard. What is lost in a step still arcs in
 * it, so that neither player has the first hand.
 */
final class Combat
{
    /** How far from the place it guards a unit goes for an enemy, in cells. */
    static final double GUARD = 7.0;
    /** What an arc warms where it strikes, in degrees. */
    static final double HEAT = 4.0;
    /** The share of its range a unit comes to, so that an enemy that moves a little is still in it. */
    private static final double CLOSE = 0.9;
    /** How far a unit that stopped chasing can be from the place it guards, in cells. */
    private static final double HOME = 1.0;
    /** The size of the burst of a unit, in cells. */
    private static final double BURST = 1.6;
    /** The size of the burst of a component, as a share of its width. */
    private static final double WIDE_BURST = 1.5;

    /** What both players share. */
    private final Terrain terrain;
    /** What each player has. */
    private final Colony[] colonies;
    /** What shows of the fights. */
    private final Effects effects;
    /** The chances of the damage. */
    private final RandomSource random;

    /**
     * Create the fights.
     * 
     * @param terrain What both players share.
     * @param colonies What each player has, at the rank of its side.
     * @param effects What shows of the fights.
     * @param seed The seed of the chances.
     */
    Combat(Terrain terrain, Colony[] colonies, Effects effects, long seed)
    {
        super();
        this.terrain = terrain;
        this.colonies = colonies;
        this.effects = effects;
        random = new RandomSource(seed);
    }

    /**
     * Fight for one step, then take away what is lost.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    void update(double stepSeconds)
    {
        final List<Unit> units = terrain.getUnits();
        for (int i = 0; i < units.size(); i++)
        {
            final Unit unit = units.get(i);
            if (unit.getFight() != null && !unit.isLost() && !unit.isDormant())
            {
                fight(unit, unit.getFight(), unit.getKind().getWeapon(), stepSeconds);
            }
        }
        final Layout layout = terrain.getLayout();
        for (int i = 0; i < layout.size(); i++)
        {
            final Side side = layout.getSide(i);
            if (side != null && colonies[side.ordinal()].isReady(i))
            {
                defend(colonies[side.ordinal()], i);
            }
        }
        clear();
    }

    /**
     * Fight with a unit for one step.
     * 
     * @param unit The unit.
     * @param fight What it is at.
     * @param weapon What it fights with.
     * @param stepSeconds The duration of the step, in seconds.
     */
    private void fight(Unit unit, Fight fight, Weapon weapon, double stepSeconds)
    {
        final boolean looks = fight.update(stepSeconds);
        if (fight.getTarget() != Target.NONE && !terrain.isStanding(fight.getTarget(), unit.getSide().getOther()))
        {
            fight.forget();
        }
        if (fight.isReady())
        {
            shoot(unit, fight, weapon);
        }
        if (looks && fight.isOrdered())
        {
            approach(unit, fight.getTarget(), weapon);
        }
        else if (looks && (fight.isChasing() || !unit.isMoving()))
        {
            guard(unit, fight, weapon);
        }
    }

    /**
     * Arc with a unit at the enemy it goes for, or else at the nearest one in its range.
     * 
     * @param unit The unit.
     * @param fight What it is at.
     * @param weapon What it fights with.
     */
    private void shoot(Unit unit, Fight fight, Weapon weapon)
    {
        final boolean aimed = isWithin(fight.getTarget(), unit.getX(), unit.getY(), weapon.range());
        final int victim = aimed ? fight.getTarget()
                                 : find(unit.getSide().getOther(), unit.getX(), unit.getY(), weapon.range());
        if (victim != Target.NONE)
        {
            if (!unit.isMoving())
            {
                unit.face(terrain.getX(victim), terrain.getY(victim));
            }
            fight.arc(weapon.period());
            arc(unit.getSide(), unit.getX(), unit.getY(), victim, weapon);
        }
    }

    /**
     * Go for an enemy near the place a unit guards, or back to this place without any.
     * 
     * @param unit The unit.
     * @param fight What it is at.
     * @param weapon What it fights with.
     */
    private void guard(Unit unit, Fight fight, Weapon weapon)
    {
        final double x = fight.isChasing() ? fight.getHoldX() : unit.getX();
        final double y = fight.isChasing() ? fight.getHoldY() : unit.getY();
        final int enemy = find(unit.getSide().getOther(), x, y, GUARD);
        if (enemy != Target.NONE)
        {
            fight.chase(enemy, unit.getX(), unit.getY());
            approach(unit, enemy, weapon);
        }
        else if (fight.isChasing())
        {
            final Router router = terrain.getRouter();
            if (unit.getSquare(x, y) > HOME * HOME)
            {
                router.send(unit, router.findFree(unit, x, y));
            }
            fight.stop();
        }
    }

    /**
     * Come to an enemy until it is in range, unless the unit goes already to a place where it is.
     * 
     * @param unit The unit.
     * @param enemy The enemy.
     * @param weapon What the unit fights with.
     */
    private void approach(Unit unit, int enemy, Weapon weapon)
    {
        final int last = unit.getPathLength() - 1;
        final double x = unit.isMoving() ? unit.getPathX(last) : unit.getX();
        final double y = unit.isMoving() ? unit.getPathY(last) : unit.getY();
        if (!isWithin(enemy, x, y, weapon.range()))
        {
            terrain.send(unit, enemy, weapon.range() * CLOSE, null);
        }
    }

    /**
     * Arc with a spark gap at the nearest enemy in its range.
     * 
     * @param colony What its player has.
     * @param footprint Its footprint.
     */
    private void defend(Colony colony, int footprint)
    {
        final Weapon weapon = ComponentKind.SPARK_GAP.getWeapon();
        final double x = terrain.getX(footprint);
        final double y = terrain.getY(footprint);
        final int victim = find(colony.getSide().getOther(), x, y, weapon.range());
        if (victim != Target.NONE)
        {
            colony.arc(footprint);
            arc(colony.getSide(), x, y, victim, weapon);
        }
    }

    /**
     * Find the nearest enemy around a place: a unit first, then a component. A dormant unit is left alone: it is
     * harmless, and worth its copper.
     * 
     * @param side The player it belongs to.
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @param reach How far it is found, in cells.
     * @return The target, {@link Target#NONE} if none.
     */
    private int find(Side side, double x, double y, double reach)
    {
        int found = Target.NONE;
        double best = reach * reach;
        final List<Unit> units = terrain.getUnits();
        for (int i = 0; i < units.size(); i++)
        {
            final Unit unit = units.get(i);
            if (unit.getSide() == side && !unit.isLost() && !unit.isDormant() && unit.getSquare(x, y) <= best)
            {
                best = unit.getSquare(x, y);
                found = Target.ofUnit(i);
            }
        }
        return found == Target.NONE ? findComponent(side, x, y, reach) : found;
    }

    /**
     * Find the nearest component around a place.
     * 
     * @param side The player it belongs to.
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @param reach How far it is found, in cells.
     * @return The footprint, {@link Target#NONE} if none.
     */
    private int findComponent(Side side, double x, double y, double reach)
    {
        int found = Target.NONE;
        double best = reach;
        for (int i = 0; i < terrain.getLayout().size(); i++)
        {
            if (terrain.isStanding(i, side) && terrain.getDistance(i, x, y) <= best)
            {
                best = terrain.getDistance(i, x, y);
                found = i;
            }
        }
        return found;
    }

    /**
     * Check if a target is within a distance of a place.
     * 
     * @param target The target, {@link Target#NONE} for none.
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @param range The distance, in cells.
     * @return <code>true</code> if it is.
     */
    private boolean isWithin(int target, double x, double y, double range)
    {
        return target != Target.NONE && terrain.getDistance(target, x, y) <= range;
    }

    /**
     * Arc at an enemy.
     * 
     * @param side The player who does.
     * @param x The start of the arc, horizontally, in cells.
     * @param y The start of the arc, vertically, in cells.
     * @param victim The enemy.
     * @param weapon What arcs.
     */
    private void arc(Side side, double x, double y, int victim, Weapon weapon)
    {
        final double toX = terrain.getX(victim);
        final double toY = terrain.getY(victim);
        final Colony struck = colonies[side.getOther().ordinal()];
        final int damage = struck.shield(toX, toY, random.nextInt(weapon.least(), weapon.most()));
        effects.arc(side, weapon, x, y, toX, toY);
        terrain.getClimate().warm(toX, toY, HEAT);
        if (Target.isUnit(victim))
        {
            terrain.getUnits().get(Target.getUnit(victim)).hurt(damage);
        }
        else if (terrain.getSite(victim) != null)
        {
            terrain.getSite(victim).hurt(damage);
        }
        else
        {
            struck.strike(victim, damage);
        }
    }

    /**
     * Take away the units and the components whose life is over, and what was being soldered and is undone.
     */
    private void clear()
    {
        final List<Unit> units = terrain.getUnits();
        for (int i = 0; i < units.size(); i++)
        {
            final Unit unit = units.get(i);
            if (!unit.isLost() && unit.getLife() <= 0.0)
            {
                unit.lose();
                colonies[unit.getSide().ordinal()].assign(unit, Target.NONE);
                effects.burst(unit.getSide(), unit.getX(), unit.getY(), BURST);
            }
        }
        final Layout layout = terrain.getLayout();
        for (int i = 0; i < layout.size(); i++)
        {
            final Side side = layout.getSide(i);
            final Site site = terrain.getSite(i);
            if (side != null && colonies[side.ordinal()].getBreaker().getLife(i) <= 0.0)
            {
                colonies[side.ordinal()].lose(i);
                burst(side, i);
            }
            else if (site != null && site.isUndone())
            {
                terrain.setSite(i, null);
                burst(site.getSide(), i);
            }
        }
    }

    /**
     * Show the burst of a component.
     * 
     * @param side The player who loses it.
     * @param footprint Its footprint.
     */
    private void burst(Side side, int footprint)
    {
        final double size = terrain.getLayout().getFootprint(footprint).width() * WIDE_BURST;
        effects.burst(side, terrain.getX(footprint), terrain.getY(footprint), size);
    }
}
