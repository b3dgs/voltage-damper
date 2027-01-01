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

import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.world.World;

/**
 * A player driven by the computer. It gives the orders a player gives, through the
 * {@link com.b3dgs.voltagedamper.world.Colony} of its side, sees what a player sees, and has the same copper, current
 * and fields: it has no other advantage. It thinks at a fixed pace, so the same match gives the same orders everywhere.
 */
public final class Opponent
{
    /** The time between two thoughts, in seconds. */
    public static final double THINK = 0.5;

    /** The economy. */
    private final Steward steward;
    /** The fights. */
    private final General general;
    /** The time before the next thought, in seconds. */
    private double wait = THINK;

    /**
     * Create the computer player.
     * 
     * @param world The match.
     * @param side The side it plays.
     */
    public Opponent(World world, Side side)
    {
        super();
        final Survey survey = new Survey(world, side);
        steward = new Steward(survey);
        general = new General(survey);
    }

    /**
     * Advance by one fixed step, before the match does.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(double stepSeconds)
    {
        wait -= stepSeconds;
        if (wait <= 0.0)
        {
            wait += THINK;
            steward.think();
            general.think(steward.isStuck());
        }
    }
}
