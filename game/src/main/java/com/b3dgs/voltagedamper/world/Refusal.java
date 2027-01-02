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

import com.b3dgs.voltagedamper.roster.Boost;
import com.b3dgs.voltagedamper.roster.Buildable;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;

/**
 * Why a player cannot order now one of the choices of a footprint.
 */
public enum Refusal
{
    /** The copper is missing. */
    COPPER("copper"),
    /** No Solderer that obeys is free. */
    SOLDERER("solderer"),
    /** The component has as much to make as it takes. */
    FULL("full"),
    /** The component makes nothing that an overclock would make faster. */
    IDLE("idle"),
    /** The last overclock is too near. */
    COOLING("cooling");

    /** The end of the key of its text. */
    private final String text;

    /**
     * Create the reason.
     * 
     * @param text The end of the key of its text.
     */
    Refusal(String text)
    {
        this.text = text;
    }

    /**
     * Find why a player cannot order a choice now.
     * 
     * @param colony What the player has.
     * @param unit The rank of the selected unit, {@link World#NONE} for none.
     * @param footprint The footprint.
     * @param kind One of its choices.
     * @return The reason, <code>null</code> if the player can order it.
     */
    public static Refusal find(Colony colony, int unit, int footprint, Buildable kind)
    {
        final Refusal refusal;
        if (kind == Boost.OVERCLOCK)
        {
            refusal = findOverclock(colony, footprint);
        }
        else if (colony.getCopper() < kind.getCost())
        {
            refusal = COPPER;
        }
        else if (kind instanceof ComponentKind)
        {
            refusal = colony.findWorker(UnitKind.SOLDERER, unit, footprint) == World.NONE ? SOLDERER : null;
        }
        else
        {
            final Workshop workshop = colony.getWorkshop(footprint);
            refusal = workshop != null && workshop.getCount() >= Workshop.CAPACITY ? FULL : null;
        }
        return refusal;
    }

    /**
     * Find why a player cannot overclock a component now.
     * 
     * @param colony What the player has.
     * @param footprint The footprint of the component.
     * @return The reason, <code>null</code> if the player can.
     */
    private static Refusal findOverclock(Colony colony, int footprint)
    {
        final Workshop workshop = colony.getWorkshop(footprint);
        final Refusal refusal;
        if (workshop == null || workshop.getCount() == 0)
        {
            refusal = IDLE;
        }
        else
        {
            refusal = colony.getOverclock().isReady(footprint) ? null : COOLING;
        }
        return refusal;
    }

    /**
     * Get the end of the key of its text.
     * 
     * @return The end of the key.
     */
    public String getText()
    {
        return text;
    }
}
