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
package com.b3dgs.voltagedamper.power;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.voltagedamper.Game;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.BoardLoader;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.Placement;
import com.b3dgs.voltagedamper.board.Source;
import com.b3dgs.voltagedamper.board.Trace;

/**
 * Test {@link PowerGrid}.
 */
final class PowerGridTest
{
    /** The rank of the Transformer. */
    private static final int TRANSFORMER = 0;
    /** The rank of the first relay of the line. */
    private static final int FIRST = 1;
    /** The rank of the coil between the relays. */
    private static final int COIL = 2;
    /** The rank of the last relay of the line. */
    private static final int LAST = 3;
    /** The rank of a relay no trace joins. */
    private static final int ALONE = 4;

    /** A source, then on one line of traces a Transformer, a relay, a coil and a relay, and a relay apart. */
    private final Board board = createBoard(new Source("S", 1.0, 10.0));

    /**
     * Create the board of the test.
     * 
     * @param source Its source.
     * @return The board.
     */
    private static Board createBoard(Source source)
    {
        final Footprint transformer = new Footprint("T", 2, 8, 4, 4, false);
        final Footprint first = new Footprint("D1", 20, 9, 2, 1, false);
        final Footprint coil = new Footprint("L", 24, 9, 2, 2, false);
        final Footprint last = new Footprint("D2", 28, 9, 2, 1, false);
        final Footprint alone = new Footprint("D3", 50, 9, 2, 1, false);
        final Footprint empty = new Footprint("D4", 40, 9, 2, 1, false);
        return new Board("test",
                         64,
                         20,
                         List.of(transformer, first, coil, last, alone, empty),
                         List.of(new Trace(0.3, new double[] {1.0, 10.0, 2.5, 10.0}),
                                 new Trace(0.3, new double[] {5.5, 9.5, 20.5, 9.5}),
                                 new Trace(0.3, new double[] {24.5, 9.5, 21.5, 9.5}),
                                 new Trace(0.3, new double[] {25.5, 9.5, 28.5, 9.5}),
                                 new Trace(0.3, new double[] {29.5, 9.5, 40.5, 9.5}),
                                 new Trace(0.3, new double[] {41.5, 9.5, 50.5, 9.5})),
                         List.of(new Placement(transformer, PowerGrid.TRANSFORMER),
                                 new Placement(first, PowerGrid.RELAY),
                                 new Placement(coil, "coil"),
                                 new Placement(last, PowerGrid.RELAY),
                                 new Placement(alone, PowerGrid.RELAY)),
                         List.of(source),
                         List.of());
    }

    /**
     * Create the test.
     */
    PowerGridTest()
    {
        super();
    }

    /**
     * Test that the power goes from the source along the traces, whatever their way, but not over an empty footprint.
     */
    @Test
    void testPowered()
    {
        final PowerGrid grid = new PowerGrid(board);

        assertEquals(5, grid.size());
        assertTrue(grid.isPowered(TRANSFORMER));
        assertTrue(grid.isPowered(FIRST));
        assertTrue(grid.isPowered(COIL));
        assertTrue(grid.isPowered(LAST));
        assertFalse(grid.isPowered(ALONE));
        assertTrue(grid.isLive(0));
        assertTrue(grid.isLive(1));
        assertTrue(grid.isLive(2));
        assertTrue(grid.isLive(3));
        assertFalse(grid.isLive(4));
        assertFalse(grid.isLive(5));
    }

    /**
     * Test that a Transformer that no trace joins to a source gives nothing.
     */
    @Test
    void testNoSource()
    {
        final PowerGrid grid = new PowerGrid(createBoard(new Source("S", 1.0, 11.0)));

        for (int i = 0; i < grid.size(); i++)
        {
            assertFalse(grid.isPowered(i));
            assertEquals(0.0, grid.getRadius(i));
        }
        assertFalse(grid.isLive(0));
        assertFalse(grid.isInField(4.0, 10.0));
    }

    /**
     * Test that only a powered Transformer and the powered relays give a field, a disc with its edge.
     */
    @Test
    void testField()
    {
        final PowerGrid grid = new PowerGrid(board);

        assertEquals(PowerGrid.TRANSFORMER_RADIUS, grid.getRadius(TRANSFORMER));
        assertEquals(PowerGrid.RELAY_RADIUS, grid.getRadius(LAST));
        assertEquals(0.0, grid.getRadius(COIL));
        assertEquals(0.0, grid.getRadius(ALONE));
        assertEquals(29.0, grid.getX(LAST));
        assertEquals(9.5, grid.getY(LAST));
        assertTrue(grid.isInField(34.0, 9.5));
        assertFalse(grid.isInField(34.01, 9.5));
        assertFalse(grid.isInField(33.0, 13.0));
        assertTrue(grid.isInField(4.0, 20.0));
        assertFalse(grid.isInField(51.0, 9.5));
    }

    /**
     * Test that a relay switched off takes its field away with all that it fed, and gives them back.
     */
    @Test
    void testToggle()
    {
        final PowerGrid grid = new PowerGrid(board);
        final int changes = grid.getChanges();
        grid.toggle(FIRST);

        assertTrue(grid.isOff(FIRST));
        assertTrue(grid.isPowered(TRANSFORMER));
        assertFalse(grid.isPowered(FIRST));
        assertFalse(grid.isPowered(COIL));
        assertFalse(grid.isPowered(LAST));
        assertFalse(grid.isOff(LAST));
        assertFalse(grid.isLive(1));
        assertFalse(grid.isInField(29.0, 9.5));
        assertEquals(changes + 1, grid.getChanges());

        grid.toggle(FIRST);

        assertFalse(grid.isOff(FIRST));
        assertTrue(grid.isPowered(LAST));
        assertTrue(grid.isInField(29.0, 9.5));
        assertThrows(IllegalArgumentException.class, () -> grid.toggle(TRANSFORMER));
    }

    /**
     * Test that a relay is found on its footprint and around it, and no other component is.
     */
    @Test
    void testFindRelay()
    {
        final PowerGrid grid = new PowerGrid(board);

        assertEquals(FIRST, grid.findRelay(20.1, 9.9, 0.0));
        assertEquals(PowerGrid.NONE, grid.findRelay(19.6, 9.5, 0.0));
        assertEquals(FIRST, grid.findRelay(19.6, 9.5, 0.5));
        assertEquals(PowerGrid.NONE, grid.findRelay(22.6, 9.5, 0.5));
        assertEquals(PowerGrid.NONE, grid.findRelay(21.0, 8.4, 0.5));
        assertEquals(PowerGrid.NONE, grid.findRelay(21.0, 10.6, 0.5));
        assertEquals(PowerGrid.NONE, grid.findRelay(25.0, 10.0, 0.5));
    }

    /**
     * Test the board of the game: every relay is powered, one field joins them to the Transformer, and a part of the
     * board stays out of it.
     */
    @Test
    void testGameBoard()
    {
        final Board radio = BoardLoader.load(Game.createResources(), "radio");
        final PowerGrid grid = new PowerGrid(radio);
        for (int i = 0; i < grid.size(); i++)
        {
            assertEquals(grid.isRelay(i) || grid.getRadius(i) > 0.0, grid.getRadius(i) > 0.0);
        }

        assertTrue(grid.isInField(7.0, 16.0));
        assertTrue(grid.isInField(36.0, 16.0));
        assertFalse(grid.isInField(45.0, 27.0));
        assertFalse(grid.isInField(45.0, 3.0));
    }
}
