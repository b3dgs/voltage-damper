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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.voltagedamper.Game;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.BoardLoader;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;
import com.b3dgs.voltagedamper.world.World;

/**
 * Test {@link Opponent}: what it builds and makes, its attacks, and whole matches.
 */
final class OpponentTest
{
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / Game.RATE;
    /** The longest match, in seconds. */
    private static final int LONGEST = 1800;
    /** The time both players have taken their second source of the large board by, in seconds. */
    private static final int GROWTH = 420;

    /** The board of the game. */
    private final Board board = BoardLoader.load(Game.createResources(), "radio");

    /**
     * Create the test.
     */
    OpponentTest()
    {
        super();
    }

    /**
     * Play a match until its end or for a time.
     * 
     * @param world The match.
     * @param players Who plays it.
     * @param seconds The time.
     * @return The number of steps played.
     */
    private static long play(World world, List<Opponent> players, double seconds)
    {
        final long steps = Math.round(seconds * Game.RATE);
        long played = 0L;
        while (played < steps && world.getWinner() == null)
        {
            for (final Opponent player : players)
            {
                player.update(STEP);
            }
            world.update(STEP);
            played++;
        }
        return played;
    }

    /**
     * Test that the computer starts an economy, with the copper and the current everyone has.
     */
    @Test
    void testEconomy()
    {
        final World world = new World(board);
        final Survey survey = new Survey(world, Side.OPPONENT);
        play(world, List.of(new Opponent(world, Side.OPPONENT)), 100.0);

        assertEquals(1, survey.count(ComponentKind.MICROPROCESSOR));
        assertTrue(survey.count(UnitKind.SMELTER) > 1);
        assertTrue(survey.count(UnitKind.STATIC) + survey.count(UnitKind.ARC_CASTER) > 0);
        assertTrue(world.getColony(Side.OPPONENT).getCopper() >= 0);
        assertFalse(world.getColony(Side.OPPONENT).getBreaker().isTripped());
        assertEquals(3, new Survey(world, Side.PLAYER).count(UnitKind.SOLDERER)
                        + new Survey(world, Side.PLAYER).count(UnitKind.SMELTER));
    }

    /**
     * Test that a player who does nothing loses, but not at once.
     */
    @Test
    void testBeatsNobody()
    {
        final World world = new World(board);
        final long steps = play(world, List.of(new Opponent(world, Side.OPPONENT)), LONGEST);

        assertEquals(Side.OPPONENT, world.getWinner());
        assertTrue(steps > 120 * Game.RATE, Long.toString(steps));
    }

    /**
     * Test that two computers play a whole match to its end, the same one each time.
     */
    @Test
    void testWholeMatch()
    {
        final long[] steps = new long[2];
        final int[] units = new int[steps.length];
        for (int i = 0; i < steps.length; i++)
        {
            final World world = new World(board);
            final List<Opponent> players = List.of(new Opponent(world, Side.PLAYER),
                                                   new Opponent(world, Side.OPPONENT));

            assertNull(world.getWinner());

            steps[i] = play(world, players, LONGEST);
            units[i] = world.getUnitCount();

            assertNotNull(world.getWinner());
        }

        assertTrue(steps[0] > 5 * 60 * Game.RATE, Long.toString(steps[0]));
        assertEquals(steps[0], steps[1]);
        assertEquals(units[0], units[1]);
    }

    /**
     * Test a whole match of two computers on the large board: it ends, and both take their second source.
     */
    @Test
    void testLargeBoard()
    {
        final World world = new World(BoardLoader.load(Game.createResources(), "console"));
        final List<Opponent> players = List.of(new Opponent(world, Side.PLAYER), new Opponent(world, Side.OPPONENT));
        play(world, players, GROWTH);

        assertNull(world.getWinner());
        for (final Side side : Side.values())
        {
            assertEquals(2, new Survey(world, side).count(ComponentKind.TRANSFORMER), side.name());
        }

        final long steps = play(world, players, LONGEST - GROWTH);

        assertNotNull(world.getWinner());
        assertTrue(steps > 0L);
    }

    /**
     * Test that the computer gives no order once it has nothing left that obeys.
     */
    @Test
    void testNothingLeft()
    {
        final World world = new World(new Board("none", 20, 20, List.of(), List.of(), List.of(), List.of(), List.of()));

        assertEquals(Game.RATE, play(world, List.of(new Opponent(world, Side.OPPONENT)), 1.0));
        assertEquals(0, world.getUnitCount());
    }
}
