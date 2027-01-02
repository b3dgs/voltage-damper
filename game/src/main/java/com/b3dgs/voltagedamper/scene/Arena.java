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
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.BoardLoader;
import com.b3dgs.voltagedamper.board.Pulses;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.power.Layout;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.view.BoardView;
import com.b3dgs.voltagedamper.world.World;

/**
 * A board with its view and the matches on it, one after the other: those of the player, or those of two computers
 * under the title, whose view goes over the board slowly.
 */
final class Arena
{
    /** The middle of the board, as a share of its size. */
    private static final double MIDDLE = 0.5;
    /** How far from the middle of the board the view goes under the title, as a share of its size. */
    private static final double DRIFT = 0.3;
    /** The turn of this way in one second, horizontally, in radians. */
    private static final double DRIFT_X = 0.05;
    /** The turn of this way in one second, vertically, in radians. */
    private static final double DRIFT_Y = 0.037;

    /** The board. */
    private final Board board;
    /** The pulses of current. */
    private final Pulses pulses;
    /** The view. */
    private final BoardView view;
    /** The state of the actions of the player. */
    private final InputState input;
    /** <code>true</code> if the player plays. */
    private final boolean played;
    /** The match. */
    private Match match;
    /** The number of matches before this one. */
    private int matches;
    /** The time since the start, in seconds. */
    private double time;

    /**
     * Load a board and start a match on it.
     * 
     * @param resources The game resources.
     * @param name The name of the board.
     * @param input The state of the actions of the player.
     * @param played <code>true</code> if the player plays, <code>false</code> for two computers.
     * @return The board and its match.
     * @throws com.b3dgs.lionengine.DefinitionException If the board is invalid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the board cannot be read.
     */
    static Arena load(Resources resources, String name, InputState input, boolean played)
    {
        return new Arena(resources, name, input, played);
    }

    /**
     * Load a board and start a match on it.
     * 
     * @param resources The game resources.
     * @param name The name of the board.
     * @param input The state of the actions of the player.
     * @param played <code>true</code> if the player plays, <code>false</code> for two computers.
     * @throws com.b3dgs.lionengine.DefinitionException If the board is invalid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the board cannot be read.
     */
    private Arena(Resources resources, String name, InputState input, boolean played)
    {
        super();
        board = BoardLoader.load(resources, name);
        pulses = new Pulses(board);
        view = new BoardView(board.width(), board.height());
        this.input = input;
        this.played = played;
        match = new Match(board, input, World.SEED, played);
        final Layout layout = match.getWorld().getLayout();
        final PowerGrid grid = match.getWorld().getColony(Side.PLAYER).getGrid();
        for (int i = 0; i < layout.size() && played; i++)
        {
            if (layout.getSide(i) == Side.PLAYER && layout.getKind(i) == ComponentKind.TRANSFORMER)
            {
                view.setHome(grid.getX(i), grid.getY(i));
            }
        }
        view.home();
        drift();
    }

    /**
     * Start another match on the board, with other chances. Nothing of the last one is kept.
     */
    void restart()
    {
        matches++;
        match = new Match(board, input, World.SEED + matches, played);
        view.home();
        drift();
    }

    /**
     * Advance by one fixed step.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    void update(double stepSeconds)
    {
        time += stepSeconds;
        pulses.update(stepSeconds);
        match.update(stepSeconds);
        drift();
    }

    /**
     * Put the view on its way over the board, under the title.
     */
    private void drift()
    {
        if (!played)
        {
            // From the lit side of the first player
            view.center(board.width() * (MIDDLE - DRIFT * Math.cos(time * DRIFT_X)),
                        board.height() * (MIDDLE + DRIFT * Math.sin(time * DRIFT_Y)));
        }
    }

    /**
     * Check if the player plays.
     * 
     * @return <code>true</code> if it does, <code>false</code> for two computers.
     */
    boolean isPlayed()
    {
        return played;
    }

    /**
     * Get the board.
     * 
     * @return The board.
     */
    Board getBoard()
    {
        return board;
    }

    /**
     * Get the pulses of current.
     * 
     * @return The pulses.
     */
    Pulses getPulses()
    {
        return pulses;
    }

    /**
     * Get the view.
     * 
     * @return The view.
     */
    BoardView getView()
    {
        return view;
    }

    /**
     * Get the match.
     * 
     * @return The match.
     */
    Match getMatch()
    {
        return match;
    }
}
