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
package com.b3dgs.voltagedamper.audio;

import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.power.Layout;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;
import com.b3dgs.voltagedamper.roster.Weapon;
import com.b3dgs.voltagedamper.view.BoardView;
import com.b3dgs.voltagedamper.view.Marks;
import com.b3dgs.voltagedamper.world.Colony;
import com.b3dgs.voltagedamper.world.Effects;
import com.b3dgs.voltagedamper.world.Target;
import com.b3dgs.voltagedamper.world.Unit;
import com.b3dgs.voltagedamper.world.World;

/**
 * Listens to a match: it compares each step with the last one and plays the sounds of what changed. It changes nothing
 * in the match, so that a match is the same with and without sound.
 */
public final class Ear
{
    /** Share of the supply the load alerts from. */
    private static final double ALERT = 0.9;
    /** Share of the supply under which the next alert is possible. */
    private static final double CALM = 0.75;
    /** The time between two sounds of work of the same kind, in seconds. */
    private static final double WORK = 0.55;
    /** The most arcs heard in a step. */
    private static final int MOST_ARCS = 2;
    /** The time between two arcs of the same kind, in seconds. */
    private static final double ARC = 0.05;
    /** What an arc adds to the heat of the fight. */
    private static final double ARC_HEAT = 0.06;
    /** The time a fight takes to be forgotten, in seconds. */
    private static final double FIGHT_TIME = 7.0;
    /** How much of the drum is heard without any load. */
    private static final double DRIVE = 0.3;
    /** Gain of the buzz of a grid at its limit. */
    private static final double HUM = 0.35;
    /** Size from which a burst is the one of a component, in cells. */
    private static final double WIDE = 1.8;

    /** What plays the sounds. */
    private final Speaker speaker;
    /** The match. */
    private final World world;
    /** What the player has. */
    private final Colony player;
    /** What the player points at. */
    private final Marks marks;
    /** The component of each footprint at the last step, <code>null</code> for none. */
    private final ComponentKind[] kinds;
    /** The units that fight, in order. */
    private final UnitKind[] units = UnitKind.values();
    /** The time before the next arc of each unit that fights, the one of a component last, in seconds. */
    private final double[] arcs = new double[units.length + 1];
    /** The time before the next sound of work of each kind of unit, in seconds. */
    private final double[] works = new double[units.length];
    /** The effects heard. */
    private long effects;
    /** The units heard. */
    private int count;
    /** The unit selected at the last step. */
    private int selected = World.NONE;
    /** The footprint whose ring was open at the last step. */
    private int opened = PowerGrid.NONE;
    /** The orders heard. */
    private int orders;
    /** What was left of the last order refused. */
    private double refusal;
    /** <code>true</code> if something was tripped at the last step. */
    private boolean tripped;
    /** <code>true</code> once the alert was heard. */
    private boolean alerted;
    /** <code>true</code> once the end was heard. */
    private boolean over;
    /** The heat of the fight, from 0 to 1. */
    private double fight;

    /**
     * Listen to a match from now: what it has already is not heard.
     * 
     * @param speaker What plays the sounds.
     * @param world The match.
     * @param marks What the player points at.
     */
    public Ear(Speaker speaker, World world, Marks marks)
    {
        super();
        this.speaker = speaker;
        this.world = world;
        this.marks = marks;
        player = world.getColony(Side.PLAYER);
        final Layout layout = world.getLayout();
        kinds = new ComponentKind[layout.size()];
        for (int i = 0; i < kinds.length; i++)
        {
            kinds[i] = layout.getSide(i) == null ? null : layout.getKind(i);
        }
        count = world.getUnitCount();
        effects = world.getEffects().getCount();
    }

    /**
     * Play the sounds of what changed in one fixed step.
     * 
     * @param view The view, whose center hears.
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(BoardView view, double stepSeconds)
    {
        speaker.listen(view.getCenterX(), view.getCenterY(), Math.max(1.0, view.getCellsWide()));
        fight = Math.max(0.0, fight - stepSeconds / FIGHT_TIME);
        for (int i = 0; i < arcs.length; i++)
        {
            arcs[i] -= stepSeconds;
        }
        hearEffects();
        hearComponents();
        hearUnits();
        hearWork(view, stepSeconds);
        hearGrid();
        hearPlayer();
        if (world.getWinner() != null && !over)
        {
            over = true;
            speaker.play(world.getWinner() == Side.PLAYER ? Cue.VICTORY : Cue.DEFEAT);
        }
        speaker.hum(HUM * getStress());
    }

    /**
     * Get how much of the drum of the music the match asks.
     * 
     * @return The share, from 0 to 1.
     */
    public double getDrive()
    {
        return over ? 0.0 : Math.min(1.0, DRIVE + (1.0 - DRIVE) * Math.max(fight, getStress()));
    }

    /**
     * Get how much of the lead of the music the match asks.
     * 
     * @return The share, from 0 to 1.
     */
    public double getFight()
    {
        return over ? 0.0 : fight;
    }

    /**
     * Get the share of the supply the player takes.
     * 
     * @return The share, from 0 to 1.
     */
    private double getStress()
    {
        final int supply = player.getSupply();
        return supply <= 0 ? 0.0 : Math.min(1.0, player.getLoad() / (double) supply);
    }

    /**
     * Play the arcs and the bursts since the last step.
     */
    private void hearEffects()
    {
        final Effects shown = world.getEffects();
        int heard = 0;
        for (long i = Math.max(effects, shown.getCount() - Effects.CAPACITY); i < shown.getCount(); i++)
        {
            final int effect = Effects.getRank(i);
            if (shown.isBurst(effect))
            {
                final Cue cue = shown.getSize(effect) < WIDE ? Cue.LOST_UNIT : Cue.LOST_PART;
                speaker.play(cue, shown.getFromX(effect), shown.getFromY(effect));
            }
            else
            {
                fight = Math.min(1.0, fight + ARC_HEAT);
                if (heard < MOST_ARCS && hearArc(shown, effect))
                {
                    heard++;
                }
            }
        }
        effects = shown.getCount();
    }

    /**
     * Play an arc, unless one of the same kind has just started.
     * 
     * @param shown The effects.
     * @param effect The arc.
     * @return <code>true</code> if it is heard.
     */
    private boolean hearArc(Effects shown, int effect)
    {
        final Weapon weapon = shown.getWeapon(effect);
        int kind = 0;
        while (kind < units.length && units[kind].getWeapon() != weapon)
        {
            kind++;
        }
        final boolean heard = arcs[kind] <= 0.0;
        if (heard)
        {
            arcs[kind] = ARC;
            final String part = kind < units.length ? units[kind].getPart() : ComponentKind.SPARK_GAP.getPart();
            speaker.playArc(part, shown.getFromX(effect), shown.getFromY(effect));
        }
        return heard;
    }

    /**
     * Play the components finished since the last step.
     */
    private void hearComponents()
    {
        final Layout layout = world.getLayout();
        final PowerGrid grid = player.getGrid();
        for (int i = 0; i < kinds.length; i++)
        {
            final ComponentKind kind = layout.getSide(i) == null ? null : layout.getKind(i);
            if (kind != kinds[i])
            {
                kinds[i] = kind;
                if (kind != null)
                {
                    speaker.playPart(kind.getPart(), grid.getX(i), grid.getY(i));
                }
            }
        }
    }

    /**
     * Play the units made since the last step.
     */
    private void hearUnits()
    {
        while (count < world.getUnitCount())
        {
            final Unit unit = world.getUnit(count);
            speaker.playPart(unit.getKind().getPart(), unit.getX(), unit.getY());
            count++;
        }
    }

    /**
     * Play the work of the unit of each kind that is the nearest to the center of the view.
     * 
     * @param view The view.
     * @param stepSeconds The duration of the step, in seconds.
     */
    private void hearWork(BoardView view, double stepSeconds)
    {
        for (int i = 0; i < units.length; i++)
        {
            works[i] -= stepSeconds;
            if (works[i] <= 0.0 && units[i].getWeapon() == null)
            {
                final Unit unit = findWorker(units[i], view);
                if (unit != null)
                {
                    works[i] = WORK;
                    speaker.play(getWork(unit), unit.getX(), unit.getY());
                }
            }
        }
    }

    /**
     * Find the unit of a kind at work that is the nearest to the center of the view.
     * 
     * @param kind The kind.
     * @param view The view.
     * @return The unit, <code>null</code> if none works.
     */
    private Unit findWorker(UnitKind kind, BoardView view)
    {
        Unit found = null;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < world.getUnitCount(); i++)
        {
            final Unit unit = world.getUnit(i);
            if (unit.getKind() == kind && !unit.isLost() && unit.isWorking())
            {
                final double dx = unit.getX() - view.getCenterX();
                final double dy = unit.getY() - view.getCenterY();
                if (dx * dx + dy * dy < best)
                {
                    best = dx * dx + dy * dy;
                    found = unit;
                }
            }
        }
        return found;
    }

    /**
     * Get the sound of a unit at work.
     * 
     * @param unit The unit.
     * @return The sound.
     */
    private static Cue getWork(Unit unit)
    {
        final Cue cue;
        if (unit.getKind() == UnitKind.SOLDERER)
        {
            cue = Cue.SOLDER;
        }
        else
        {
            cue = Target.isUnit(unit.getTarget()) ? Cue.SALVAGE : Cue.EXTRACT;
        }
        return cue;
    }

    /**
     * Play what happens to the grid of the player.
     */
    private void hearGrid()
    {
        final boolean trips = player.getBreaker().isTripped();
        if (trips != tripped)
        {
            tripped = trips;
            speaker.play(trips ? Cue.TRIP : Cue.RESET);
        }
        final double stress = getStress();
        if (alerted)
        {
            alerted = stress > CALM;
        }
        else if (stress >= ALERT && !trips)
        {
            alerted = true;
            speaker.play(Cue.ALERT);
        }
    }

    /**
     * Play what the player selects and orders.
     */
    private void hearPlayer()
    {
        final int unit = marks.getSelected();
        if (unit != selected && unit != World.NONE)
        {
            final Unit chosen = world.getUnit(unit);
            speaker.playPart(chosen.getKind().getPart(), chosen.getX(), chosen.getY());
        }
        selected = unit;
        final int footprint = marks.getRing().isOpen() ? marks.getRing().getFootprint() : PowerGrid.NONE;
        if (footprint != opened && footprint != PowerGrid.NONE)
        {
            hearFootprint(footprint);
        }
        opened = footprint;
        if (marks.getOrders() != orders)
        {
            orders = marks.getOrders();
            speaker.play(Cue.ORDER);
        }
        final double refused = Math.max(marks.getRefusal(), marks.getShortage());
        if (refused > refusal)
        {
            speaker.play(Cue.REFUSE);
        }
        refusal = refused;
    }

    /**
     * Play the component of a footprint the player opens, or the one of an empty footprint.
     * 
     * @param footprint The footprint.
     */
    private void hearFootprint(int footprint)
    {
        final ComponentKind kind = kinds[footprint];
        if (kind == null)
        {
            speaker.play(Cue.FOCUS);
        }
        else
        {
            final PowerGrid grid = player.getGrid();
            speaker.playPart(kind.getPart(), grid.getX(footprint), grid.getY(footprint));
        }
    }
}
