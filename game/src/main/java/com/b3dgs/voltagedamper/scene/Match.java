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
package com.b3dgs.voltagedamper.scene;

import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.input.Commander;
import com.b3dgs.voltagedamper.opponent.Opponent;
import com.b3dgs.voltagedamper.view.BoardView;
import com.b3dgs.voltagedamper.view.Hud;
import com.b3dgs.voltagedamper.world.World;

/**
 * A match and those who play it: the player by its orders, the computer by its own. Another match is another object,
 * so that nothing of one is kept in the next.
 */
final class Match
{
    /** The state of the match. */
    private final World world;
    /** The orders of the player. */
    private final Commander commander;
    /** The computer that plays the other side. */
    private final Opponent opponent;
    /** The computer that plays the side of the player, <code>null</code> when the player does. */
    private final Opponent stand;

    /**
     * Create the match at its start.
     * 
     * @param board The board.
     * @param input The state of the actions of the player.
     * @param seed The seed of the chances.
     * @param played <code>true</code> if the player plays, <code>false</code> for two computers.
     */
    Match(Board board, InputState input, long seed, boolean played)
    {
        super();
        world = new World(board, seed);
        commander = new Commander(input, world);
        opponent = new Opponent(world, Side.OPPONENT);
        stand = played ? null : new Opponent(world, Side.PLAYER);
    }

    /**
     * Give the orders of the player for one fixed step.
     * 
     * @param view The view.
     * @param hud The interface.
     * @param stepSeconds The duration of the step, in seconds.
     */
    void command(BoardView view, Hud hud, double stepSeconds)
    {
        commander.update(view, hud, stepSeconds);
    }

    /**
     * Advance by one fixed step: each computer gives its orders, then the match goes on.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    void update(double stepSeconds)
    {
        if (stand != null)
        {
            stand.update(stepSeconds);
        }
        opponent.update(stepSeconds);
        world.update(stepSeconds);
    }

    /**
     * Get the state of the match.
     * 
     * @return The match.
     */
    World getWorld()
    {
        return world;
    }

    /**
     * Get the orders of the player.
     * 
     * @return The orders.
     */
    Commander getCommander()
    {
        return commander;
    }
}
