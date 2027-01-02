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

import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.Boost;
import com.b3dgs.voltagedamper.roster.Buildable;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;
import com.b3dgs.voltagedamper.roster.Upgrade;

/**
 * What the components of a player make: the units of its Microprocessors, the upgrades its Chipsets research, and how
 * fast, by the voltage and the overclocks.
 */
final class Industry
{
    /** What a Chipset researches. */
    private static final Upgrade[] UPGRADES = Upgrade.values();

    /** The grid of power. */
    private final PowerGrid grid;
    /** The workshop of each Microprocessor and of each Chipset of the player, <code>null</code> elsewhere. */
    private final Workshop[] workshops;
    /** What works faster for a time. */
    private final Overclock overclock;
    /** What was researched, at the rank of each upgrade. */
    private final boolean[] upgrades = new boolean[UPGRADES.length];

    /**
     * Create the workshops of a player, with nothing to make.
     * 
     * @param grid The grid of power.
     */
    Industry(PowerGrid grid)
    {
        super();
        this.grid = grid;
        workshops = new Workshop[grid.size()];
        overclock = new Overclock(grid);
        for (int i = 0; i < workshops.length; i++)
        {
            open(i);
        }
    }

    /**
     * Open the workshop of a footprint, if the player has a Microprocessor or a Chipset there.
     * 
     * @param footprint The footprint.
     */
    void open(int footprint)
    {
        if (grid.getKind(footprint) == ComponentKind.MICROPROCESSOR || isResearching(footprint))
        {
            workshops[footprint] = new Workshop();
        }
    }

    /**
     * Lose the workshop of a footprint, with what it had to make.
     * 
     * @param footprint The footprint.
     */
    void close(int footprint)
    {
        overclock.forget(footprint);
        workshops[footprint] = null;
    }

    /**
     * Forget what the component of a footprint had to make.
     * 
     * @param footprint The footprint.
     * @return The copper that was paid for it.
     */
    int clear(int footprint)
    {
        return workshops[footprint] == null ? 0 : workshops[footprint].clear();
    }

    /**
     * Update the overclocks.
     * 
     * @param stepSeconds The duration of the step in seconds.
     */
    void update(double stepSeconds)
    {
        overclock.update(stepSeconds);
    }

    /**
     * Work on what the component of a footprint makes, if it has something to make, and power.
     * 
     * @param footprint The footprint.
     * @param stepSeconds The duration of the step in seconds.
     * @return <code>true</code> once it is made.
     */
    boolean work(int footprint, double stepSeconds)
    {
        final double speed = overclock.getFactor(footprint) * grid.getVoltage(footprint);
        return isMaking(footprint) && workshops[footprint].work(stepSeconds * speed);
    }

    /**
     * Keep what a Chipset has researched.
     * 
     * @param upgrade The upgrade.
     */
    void keep(Upgrade upgrade)
    {
        upgrades[upgrade.ordinal()] = true;
    }

    /**
     * Get how many times its current a component draws.
     * 
     * @param footprint The footprint.
     * @return The factor, 0 for a workshop with nothing to make.
     */
    int getFactor(int footprint)
    {
        final boolean idle = workshops[footprint] != null && workshops[footprint].getCount() == 0;
        return idle ? 0 : overclock.getFactor(footprint);
    }

    /**
     * Add what the component of a footprint can be asked now.
     * 
     * @param footprint The footprint.
     * @param choices The list to fill.
     */
    void addChoices(int footprint, List<Buildable> choices)
    {
        if (workshops[footprint] != null && grid.isPowered(footprint))
        {
            final boolean researches = isResearching(footprint);
            for (final Buildable kind : researches ? UPGRADES : UnitKind.values())
            {
                if (isMade(footprint, kind))
                {
                    choices.add(kind);
                }
            }
            if (!researches || isMaking(footprint))
            {
                choices.add(Boost.OVERCLOCK);
            }
        }
    }

    /**
     * Order something to the component of a footprint.
     * 
     * @param footprint The footprint.
     * @param kind The unit or the upgrade.
     * @return <code>true</code> if it is ordered, <code>false</code> if the component, the power or a place is missing.
     */
    boolean add(int footprint, Buildable kind)
    {
        final Workshop workshop = workshops[footprint];
        final boolean takes = workshop != null && workshop.getCount() < Workshop.CAPACITY;
        final boolean ordered = takes && grid.isPowered(footprint) && isMade(footprint, kind);
        if (ordered)
        {
            workshop.add(kind);
        }
        return ordered;
    }

    /**
     * Overclock the component of a footprint.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if it starts, <code>false</code> if it has nothing to make or no power, or if its last
     *         overclock is too near.
     */
    boolean overclock(int footprint)
    {
        final boolean starts = isMaking(footprint) && overclock.isReady(footprint);
        if (starts)
        {
            overclock.start(footprint);
        }
        return starts;
    }

    /**
     * Get the workshop of a footprint.
     * 
     * @param footprint The footprint.
     * @return The workshop, <code>null</code> if the player has none there.
     */
    Workshop getWorkshop(int footprint)
    {
        return workshops[footprint];
    }

    /**
     * Get what works faster for a time.
     * 
     * @return The overclocks.
     */
    Overclock getOverclock()
    {
        return overclock;
    }

    /**
     * Check if the player has an upgrade.
     * 
     * @param upgrade The upgrade.
     * @return <code>true</code> if it was researched.
     */
    boolean hasUpgrade(Upgrade upgrade)
    {
        return upgrades[upgrade.ordinal()];
    }

    /**
     * Check if the component of a footprint is a Chipset of the player.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if it is.
     */
    private boolean isResearching(int footprint)
    {
        return grid.getKind(footprint) == ComponentKind.CHIPSET;
    }

    /**
     * Check if the component of a footprint is at work: it has something to make, and power.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if it is.
     */
    private boolean isMaking(int footprint)
    {
        return workshops[footprint] != null && workshops[footprint].getCount() > 0 && grid.isPowered(footprint);
    }

    /**
     * Check if the component of a footprint makes something.
     * 
     * @param footprint The footprint.
     * @param kind What is asked.
     * @return <code>true</code> if it does, and if it can be made once more.
     */
    private boolean isMade(int footprint, Buildable kind)
    {
        final boolean made;
        if (isResearching(footprint))
        {
            made = kind instanceof final Upgrade upgrade && !isResearched(upgrade);
        }
        else
        {
            made = kind instanceof UnitKind;
        }
        return made;
    }

    /**
     * Check if an upgrade needs no more order.
     * 
     * @param upgrade The upgrade.
     * @return <code>true</code> if the player has it, or if a Chipset researches it.
     */
    private boolean isResearched(Upgrade upgrade)
    {
        boolean researched = hasUpgrade(upgrade);
        for (int i = 0; i < workshops.length && !researched; i++)
        {
            researched = workshops[i] != null && workshops[i].contains(upgrade);
        }
        return researched;
    }
}
