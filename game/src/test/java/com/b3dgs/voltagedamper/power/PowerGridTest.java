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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.Game;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.BoardLoader;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.FootprintSize;
import com.b3dgs.voltagedamper.board.Placement;
import com.b3dgs.voltagedamper.board.Source;
import com.b3dgs.voltagedamper.board.Trace;
import com.b3dgs.voltagedamper.roster.ComponentKind;

/**
 * Test {@link PowerGrid}.
 */
final class PowerGridTest
{
    /** Precision of a length and of a voltage. */
    private static final double PRECISION = 1.0E-6;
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
    /** The rank of the empty footprint. */
    private static final int FREE = 5;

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
        final Footprint transformer = new Footprint("T", 2, 8, FootprintSize.LARGE, false);
        final Footprint first = new Footprint("D1", 20, 9, FootprintSize.SMALL, false);
        final Footprint coil = new Footprint("L", 24, 9, FootprintSize.MEDIUM, false);
        final Footprint last = new Footprint("D2", 28, 9, FootprintSize.SMALL, false);
        final Footprint alone = new Footprint("D3", 50, 9, FootprintSize.SMALL, false);
        final Footprint empty = new Footprint("D4", 40, 9, FootprintSize.SMALL, false);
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
                         List.of(new Placement(transformer, "transformer", Side.PLAYER, 0),
                                 new Placement(first, "diode", Side.PLAYER, 0),
                                 new Placement(coil, "coil", null, 0),
                                 new Placement(last, "diode", Side.PLAYER, 0),
                                 new Placement(alone, "diode", Side.PLAYER, 0)),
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
        final PowerGrid grid = new PowerGrid(new Layout(board), Side.PLAYER);

        assertEquals(6, grid.size());
        assertTrue(grid.isEmpty(FREE));
        assertEquals("", grid.getPart(FREE));
        assertFalse(grid.isPowered(FREE));
        assertEquals("coil", grid.getPart(COIL));
        assertNull(grid.getKind(COIL));
        assertEquals(ComponentKind.RELAY, grid.getKind(LAST));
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
        final PowerGrid grid = new PowerGrid(new Layout(createBoard(new Source("S", 1.0, 11.0))), Side.PLAYER);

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
        final PowerGrid grid = new PowerGrid(new Layout(board), Side.PLAYER);

        assertEquals(ComponentKind.TRANSFORMER.getRadius(), grid.getRadius(TRANSFORMER));
        assertEquals(ComponentKind.RELAY.getRadius() * 0.99, grid.getRadius(LAST), PRECISION);
        assertEquals(0.0, grid.getRadius(COIL));
        assertEquals(0.0, grid.getRadius(ALONE));
        assertEquals(29.0, grid.getX(LAST));
        assertEquals(9.5, grid.getY(LAST));
        assertTrue(grid.isInField(33.94, 9.5));
        assertFalse(grid.isInField(33.96, 9.5));
        assertFalse(grid.isInField(33.0, 13.0));
        assertTrue(grid.isInField(4.0, 20.0));
        assertFalse(grid.isInField(51.0, 9.5));
    }

    /**
     * Test that a relay taken away takes its field with all that it fed, and that a new one gives them back.
     */
    @Test
    void testRemoveAndPlace()
    {
        final PowerGrid grid = new PowerGrid(new Layout(board), Side.PLAYER);
        final int changes = grid.getChanges();
        grid.remove(FIRST);

        assertTrue(grid.isEmpty(FIRST));
        assertNull(grid.getKind(FIRST));
        assertTrue(grid.isPowered(TRANSFORMER));
        assertFalse(grid.isPowered(FIRST));
        assertFalse(grid.isPowered(COIL));
        assertFalse(grid.isPowered(LAST));
        assertFalse(grid.isLive(1));
        assertFalse(grid.isInField(29.0, 9.5));
        assertNotEquals(changes, grid.getChanges());

        grid.place(FIRST, ComponentKind.RELAY);

        assertTrue(grid.isPowered(LAST));
        assertTrue(grid.isInField(29.0, 9.5));

        grid.place(FREE, ComponentKind.RELAY);

        assertTrue(grid.isPowered(ALONE));
        assertThrows(IllegalArgumentException.class, () -> grid.remove(COIL));
        assertThrows(IllegalArgumentException.class, () -> grid.place(FIRST, ComponentKind.RELAY));

        grid.remove(FREE);

        assertThrows(IllegalArgumentException.class, () -> grid.place(FREE, ComponentKind.TRANSFORMER));
    }

    /**
     * Test what joins a footprint: a source, or a powered component at the other end of a trace.
     */
    @Test
    void testLinked()
    {
        final PowerGrid grid = new PowerGrid(new Layout(board), Side.PLAYER);

        assertTrue(grid.isSourced(TRANSFORMER));
        assertFalse(grid.isSourced(FIRST));
        assertTrue(grid.isLinked(FREE));
        assertFalse(grid.isLinked(ALONE));

        grid.remove(LAST);

        assertFalse(grid.isLinked(FREE));
        assertTrue(grid.isLinked(LAST));
    }

    /**
     * Test that the voltage falls beyond some length of trace and on a humid footprint, and that a Transistor near
     * brings it back.
     */
    @Test
    void testVoltage()
    {
        final PowerGrid grid = new PowerGrid(new Layout(board), Side.PLAYER);
        final int changes = grid.getChanges();

        assertEquals(1.0, grid.getVoltage(TRANSFORMER), PRECISION);
        assertEquals(1.0, grid.getVoltage(FIRST), PRECISION);
        assertEquals(0.99, grid.getVoltage(LAST), PRECISION);
        assertEquals(0.0, grid.getVoltage(ALONE), PRECISION);

        final boolean[] humid = new boolean[grid.size()];
        humid[FIRST] = true;
        grid.dampen(humid);

        assertEquals(changes + 1, grid.getChanges());
        assertTrue(grid.isDamp(FIRST));
        assertEquals(1.0 - PowerGrid.DAMP, grid.getVoltage(FIRST), PRECISION);
        assertEquals(ComponentKind.RELAY.getRadius() * (1.0 - PowerGrid.DAMP), grid.getRadius(FIRST), PRECISION);

        grid.dampen(humid.clone());

        assertEquals(changes + 1, grid.getChanges());

        final List<Placement> placements = new ArrayList<>(board.placements());
        placements.set(COIL, new Placement(board.footprints().get(COIL), "transistor", Side.PLAYER, 0));
        final PowerGrid helped = new PowerGrid(new Layout(withPlacements(placements)), Side.PLAYER);

        assertEquals(1.0, helped.getVoltage(LAST), PRECISION);
        assertTrue(helped.isNear(25.0, 10.0, ComponentKind.TRANSISTOR));
        assertFalse(helped.isNear(25.0, 2.0, ComponentKind.TRANSISTOR));
        assertFalse(helped.isNear(25.0, 10.0, ComponentKind.COIL));
    }

    /**
     * Test that a component of the device carries the power and gives no field, and that the player owns only what it
     * builds.
     */
    @Test
    void testDevice()
    {
        final List<Placement> placements = new ArrayList<>(board.placements());
        placements.set(FIRST, new Placement(board.footprints().get(FIRST), "diode", null, 0));
        final PowerGrid grid = new PowerGrid(new Layout(withPlacements(placements)), Side.PLAYER);

        assertTrue(grid.isPowered(FIRST));
        assertTrue(grid.isPowered(LAST));
        assertEquals(0.0, grid.getRadius(FIRST));

        placements.set(COIL, new Placement(board.footprints().get(COIL), "valve", Side.PLAYER, 0));
        final Board wrong = withPlacements(placements);

        assertThrows(IllegalArgumentException.class, () -> new Layout(wrong));
    }

    /**
     * Test that a footprint is found on itself and around it, the nearest one first.
     */
    @Test
    void testFind()
    {
        final PowerGrid grid = new PowerGrid(new Layout(board), Side.PLAYER);

        assertEquals(FIRST, grid.find(20.1, 9.9, 0.0));
        assertEquals(PowerGrid.NONE, grid.find(19.6, 9.5, 0.0));
        assertEquals(FIRST, grid.find(19.6, 9.5, 0.5));
        assertEquals(PowerGrid.NONE, grid.find(22.6, 9.5, 0.5));
        assertEquals(PowerGrid.NONE, grid.find(21.0, 8.4, 0.5));
        assertEquals(PowerGrid.NONE, grid.find(21.0, 10.6, 0.5));
        assertEquals(COIL, grid.find(23.2, 9.5, 1.5));
        assertEquals(FIRST, grid.find(22.8, 9.5, 1.5));
    }

    /**
     * Test the board of the game at the start: the field of the Transformer alone, and the places of the relays empty.
     */
    @Test
    void testGameBoard()
    {
        final Board radio = BoardLoader.load(Game.createResources(), "radio");
        final PowerGrid grid = new PowerGrid(new Layout(radio), Side.PLAYER);
        int fields = 0;
        for (int i = 0; i < grid.size(); i++)
        {
            fields += grid.getRadius(i) > 0.0 ? 1 : 0;
        }

        assertEquals(1, fields);
        final int fuse = grid.find(19.0, 10.5, 0.0);
        assertTrue(grid.isSplitting(fuse));
        final int end = grid.find(9.0, 7.5, 0.0);
        assertTrue(grid.isFuse(end));
        assertFalse(grid.isSplitting(end));
        grid.trip(grid.getSection(grid.find(24.0, 16.0, 0.0)));
        assertTrue(grid.isBlown(fuse));
        assertFalse(grid.isBlown(end));
        assertTrue(grid.isInField(7.0, 16.0));
        assertFalse(grid.isInField(36.0, 16.0));
    }

    /**
     * Create the board of the test with other components.
     * 
     * @param placements The components.
     * @return The board.
     */
    private Board withPlacements(List<Placement> placements)
    {
        return new Board(board.name(),
                         board.width(),
                         board.height(),
                         board.footprints(),
                         board.traces(),
                         placements,
                         board.sources(),
                         board.units());
    }

    /**
     * Test the sections: one without a fuse, two around a fuse, and one again once another way goes around it.
     */
    @Test
    void testSections()
    {
        final PowerGrid grid = new PowerGrid(new Layout(board), Side.PLAYER);

        assertEquals(TRANSFORMER, grid.getSection(LAST));
        assertEquals(PowerGrid.NONE, grid.getSection(FREE));
        assertEquals(ALONE, grid.getSection(ALONE));
        assertEquals(TRANSFORMER, grid.getCircuit(LAST));
        assertEquals(PowerGrid.NONE, grid.getCircuit(ALONE));
        assertFalse(grid.isFuse(FIRST));
        assertFalse(grid.isSplitting(FIRST));

        grid.remove(FIRST);
        grid.place(FIRST, ComponentKind.FUSE);

        assertTrue(grid.isFuse(FIRST));
        assertTrue(grid.isPowered(FIRST));
        assertTrue(grid.isSplitting(FIRST));
        assertEquals(PowerGrid.NONE, grid.getSection(FIRST));
        assertEquals(TRANSFORMER, grid.getSection(TRANSFORMER));
        assertEquals(COIL, grid.getSection(COIL));
        assertEquals(COIL, grid.getSection(LAST));
        assertEquals(TRANSFORMER, grid.getCircuit(LAST));

        final List<Trace> traces = new ArrayList<>(board.traces());
        traces.add(new Trace(0.3, new double[] {4.0, 8.5, 25.0, 9.5}));
        final List<Placement> placements = new ArrayList<>(board.placements());
        placements.set(FIRST, new Placement(board.footprints().get(FIRST), "fuse", null, 0));
        final Board joined = new Board(board.name(),
                                       board.width(),
                                       board.height(),
                                       board.footprints(),
                                       traces,
                                       placements,
                                       board.sources(),
                                       board.units());
        final PowerGrid around = new PowerGrid(new Layout(joined), Side.PLAYER);

        assertTrue(around.isFuse(FIRST));
        assertFalse(around.isSplitting(FIRST));
        assertEquals(TRANSFORMER, around.getSection(LAST));
    }

    /**
     * Test that a section that trips stops the power until it is armed, and that the components that draw current then
     * wait for their start, while the power goes through them at once.
     */
    @Test
    void testTripAndArm()
    {
        final PowerGrid grid = new PowerGrid(new Layout(board), Side.PLAYER);
        grid.remove(FIRST);
        grid.place(FIRST, ComponentKind.FUSE);
        grid.place(FREE, ComponentKind.RELAY);
        grid.trip(COIL);

        assertTrue(grid.isPowered(TRANSFORMER));
        assertTrue(grid.isPowered(FIRST));
        assertTrue(grid.isBlown(FIRST));
        assertFalse(grid.isBlown(COIL));
        assertTrue(grid.isTripped(COIL));
        assertTrue(grid.isTripped(ALONE));
        assertFalse(grid.isPowered(LAST));
        assertFalse(grid.isLive(3));
        assertFalse(grid.isInField(29.0, 9.5));

        final boolean[] ready = new boolean[grid.size()];
        grid.arm(ready);

        assertTrue(grid.isTripped(COIL));

        Arrays.fill(ready, true);
        grid.arm(ready);

        assertFalse(grid.isTripped(COIL));
        assertFalse(grid.isBlown(FIRST));
        assertTrue(grid.isPowered(COIL));
        assertTrue(grid.isWaiting(LAST));
        assertFalse(grid.isPowered(LAST));
        assertTrue(grid.isLive(3));

        grid.start(ALONE);

        assertTrue(grid.isPowered(ALONE));
        assertTrue(grid.isInField(51.0, 9.5));
        assertFalse(grid.isInField(29.0, 9.5));

        grid.trip(TRANSFORMER);

        assertFalse(grid.isWaiting(LAST));
        assertFalse(grid.isPowered(TRANSFORMER));
        assertFalse(grid.isPowered(ALONE));

        grid.remove(TRANSFORMER);

        assertFalse(grid.isTripped(TRANSFORMER));
    }

    /**
     * Test that a place several fields cover is fed by the nearest component.
     */
    @Test
    void testFeeder()
    {
        final PowerGrid grid = new PowerGrid(new Layout(board), Side.PLAYER);

        assertEquals(TRANSFORMER, grid.findFeeder(5.0, 9.5));
        assertEquals(FIRST, grid.findFeeder(18.0, 9.5));
        assertEquals(PowerGrid.NONE, grid.findFeeder(60.0, 9.5));
    }
}
