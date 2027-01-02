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

import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.board.UnitStart;
import com.b3dgs.voltagedamper.climate.Climate;
import com.b3dgs.voltagedamper.power.Layout;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;
import com.b3dgs.voltagedamper.roster.Upgrade;

/**
 * A match on a board between two players, each with its {@link Colony}. It changes only by their orders and in
 * {@link #update(double)}: the same ones at the same steps, with the same seed, give the same match everywhere. A
 * player without any Transformer left has lost, and the match stops there.
 */
public final class World
{
    /** No unit. */
    public static final int NONE = -1;
    /** The copper a Smelter extracts at once. */
    public static final int EXTRACTED = 4;
    /** The time a Smelter takes to extract it, in seconds. */
    public static final double EXTRACT_TIME = 0.5;
    /** The speed of a unit in a hot place, in share of its own. */
    public static final double HOT_PACE = 0.6;
    /** The seed of the chances of a match that gives none. */
    public static final long SEED = 2011L;

    /** What both players share. */
    private final Terrain terrain;
    /** What each player has, at the rank of its side. */
    private final Colony[] colonies;
    /** <code>true</code> for each player who had a Transformer at the start, and so can lose. */
    private final boolean[] playing;
    /** The work of the units. */
    private final Labor labor;
    /** What the match does to the climate of the board, and what it does to the components. */
    private final Conditions conditions;
    /** The fights. */
    private final Combat combat;
    /** The modes of the Smelters of each player. */
    private final Prospector[] prospectors;
    /** What shows of the fights. */
    private final Effects effects = new Effects();
    /** The player who lost, <code>null</code> while the match goes on. */
    private Side loser;

    /**
     * Create the match at its start, with the seed {@link #SEED}.
     * 
     * @param board The board.
     * @throws IllegalArgumentException If a unit or a component of a player is unknown.
     */
    public World(Board board)
    {
        this(board, SEED);
    }

    /**
     * Create the match at its start.
     * 
     * @param board The board.
     * @param seed The seed of its chances.
     * @throws IllegalArgumentException If a unit or a component of a player is unknown.
     */
    public World(Board board, long seed)
    {
        super();
        terrain = new Terrain(board);
        final Side[] sides = Side.values();
        colonies = new Colony[sides.length];
        prospectors = new Prospector[sides.length];
        playing = new boolean[sides.length];
        for (final Side side : sides)
        {
            colonies[side.ordinal()] = new Colony(side, terrain);
            prospectors[side.ordinal()] = new Prospector(getColony(side), terrain);
            playing[side.ordinal()] = hasTransformer(side);
        }
        conditions = new Conditions(terrain, colonies);
        labor = new Labor(terrain);
        combat = new Combat(terrain, colonies, effects, seed);
        for (final UnitStart start : board.units())
        {
            getColony(start.side()).add(UnitKind.of(start.kind()), start.x(), start.y());
        }
        for (final Colony colony : colonies)
        {
            colony.measure();
        }
    }

    /**
     * Advance the match by one fixed step, until it is over.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(double stepSeconds)
    {
        effects.update(stepSeconds);
        if (loser == null)
        {
            move(stepSeconds);
            combat.update(stepSeconds);
            work(stepSeconds);
            for (final Colony colony : colonies)
            {
                colony.update(stepSeconds);
            }
            for (final Prospector prospector : prospectors)
            {
                prospector.update(stepSeconds);
            }
            conditions.update(stepSeconds);
            judge();
        }
    }

    /**
     * Find the unit of a player nearest to a place.
     * 
     * @param side The player.
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @param reach How far a unit is still found, in cells.
     * @return The rank of the unit, {@link #NONE} if none.
     */
    public int findUnit(Side side, double x, double y, double reach)
    {
        int nearest = NONE;
        double best = reach * reach;
        final List<Unit> units = terrain.getUnits();
        for (int i = 0; i < units.size(); i++)
        {
            final Unit unit = units.get(i);
            if (unit.getSide() == side && !unit.isLost() && unit.getSquare(x, y) <= best)
            {
                best = unit.getSquare(x, y);
                nearest = i;
            }
        }
        return nearest;
    }

    /**
     * Check if a target of a player stands and can be fought.
     * 
     * @param target The {@link Target}: a unit, a component, or one whose soldering has begun.
     * @param side The player it must belong to.
     * @return <code>true</code> if it does.
     */
    public boolean isStanding(int target, Side side)
    {
        return terrain.isStanding(target, side);
    }

    /**
     * Get what a player has.
     * 
     * @param side The player.
     * @return Its colony.
     */
    public Colony getColony(Side side)
    {
        return colonies[side.ordinal()];
    }

    /**
     * Get the modes of the Smelters of a player.
     * 
     * @param side The player.
     * @return The modes, the manual one at the start.
     */
    public Prospector getProspector(Side side)
    {
        return prospectors[side.ordinal()];
    }

    /**
     * Get what stands on the footprints.
     * 
     * @return The layout.
     */
    public Layout getLayout()
    {
        return terrain.getLayout();
    }

    /**
     * Get what shows of the fights.
     * 
     * @return The effects.
     */
    public Effects getEffects()
    {
        return effects;
    }

    /**
     * Get the heat, the humidity and the light of the board.
     * 
     * @return The climate.
     */
    public Climate getClimate()
    {
        return terrain.getClimate();
    }

    /**
     * Get the number of units of both players since the start, those lost included.
     * 
     * @return The count.
     */
    public int getUnitCount()
    {
        return terrain.getUnits().size();
    }

    /**
     * Get a unit.
     * 
     * @param unit Its rank, the same for the whole match.
     * @return The unit.
     */
    public Unit getUnit(int unit)
    {
        return terrain.getUnits().get(unit);
    }

    /**
     * Get the copper left in the component of a footprint.
     * 
     * @param footprint The footprint.
     * @return The copper, 0 if none.
     */
    public int getDeposit(int footprint)
    {
        return terrain.getDeposit(footprint);
    }

    /**
     * Get the component being soldered on a footprint.
     * 
     * @param footprint The footprint.
     * @return The site, <code>null</code> if none.
     */
    public Site getSite(int footprint)
    {
        return terrain.getSite(footprint);
    }

    /**
     * Get the player who won.
     * 
     * @return The player, <code>null</code> while the match goes on.
     */
    public Side getWinner()
    {
        return loser == null ? null : loser.getOther();
    }

    /**
     * Move the units for one step, and charge them.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    private void move(double stepSeconds)
    {
        final List<Unit> units = terrain.getUnits();
        for (int i = 0; i < units.size(); i++)
        {
            final Unit unit = units.get(i);
            if (!unit.isLost())
            {
                final Colony colony = getColony(unit.getSide());
                final Climate climate = terrain.getClimate();
                unit.charge(colony.getGrid().isInField(unit.getX(), unit.getY()),
                            colony.hasUpgrade(Upgrade.PHOTOCELLS) && climate.isLit(unit.getX(), unit.getY()),
                            stepSeconds);
                if (unit.isDormant())
                {
                    colony.assign(unit, Target.NONE);
                }
                unit.move(climate.isHot(unit.getX(), unit.getY()) ? HOT_PACE * stepSeconds : stepSeconds);
            }
        }
    }

    /**
     * Work with the units for one step. A unit that fights works while it arcs.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    private void work(double stepSeconds)
    {
        final List<Unit> units = terrain.getUnits();
        for (int i = 0; i < units.size(); i++)
        {
            final Unit unit = units.get(i);
            if (!unit.isLost())
            {
                final boolean fights = unit.getFight() != null;
                unit.setWorking(fights ? !unit.getFight().isReady()
                                       : labor.work(getColony(unit.getSide()), unit, stepSeconds));
            }
        }
    }

    /**
     * End the match once a player has no Transformer left. When both lose the last one at once, the player of this
     * device has won.
     */
    private void judge()
    {
        for (final Colony colony : colonies)
        {
            final Side side = colony.getSide();
            if (playing[side.ordinal()] && !hasTransformer(side))
            {
                loser = side;
            }
        }
    }

    /**
     * Check if a player has a Transformer, powered or not.
     * 
     * @param side The player.
     * @return <code>true</code> if it has.
     */
    private boolean hasTransformer(Side side)
    {
        boolean found = false;
        final Layout layout = terrain.getLayout();
        for (int i = 0; i < layout.size() && !found; i++)
        {
            found = layout.getSide(i) == side && layout.getKind(i) == ComponentKind.TRANSFORMER;
        }
        return found;
    }
}
