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
package com.b3dgs.voltagedamper.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.voltagedamper.Game;
import com.b3dgs.voltagedamper.menu.Menu;

/**
 * Test {@link Board}, {@link BoardLoader}, {@link Footprint} and {@link Trace}.
 */
final class BoardTest
{
    /** Precision of a place, in cells. */
    private static final double PRECISION = 1.0E-9;
    /** The start of a board file. */
    private static final String START = "{\"format\":\"game.board\",\"version\":1,\"name\":\"test\",\"width\":16,"
                                        + "\"height\":16,";

    /**
     * Load a board written in memory.
     * 
     * @param members The members after the size: footprints, traces and parts.
     * @return The board.
     * @throws IOException If the file cannot be written.
     */
    private static Board load(String members) throws IOException
    {
        return loadFile(START + members + "}");
    }

    /**
     * Load a board file written in memory.
     * 
     * @param content The content of the file.
     * @return The board.
     * @throws IOException If the file cannot be written.
     */
    private static Board loadFile(String content) throws IOException
    {
        final MemoryProvider provider = new MemoryProvider();
        try (OutputStream output = provider.openWrite(BoardLoader.key("test")))
        {
            output.write(content.getBytes(StandardCharsets.UTF_8));
        }
        return BoardLoader.load(new Resources(provider), "test");
    }

    /**
     * Create a board with nothing but units.
     * 
     * @param width The width in cells.
     * @param height The height in cells.
     * @param units The units.
     * @return The board.
     */
    private static Board createEmpty(int width, int height, List<UnitStart> units)
    {
        return new Board("none", width, height, List.of(), List.of(), List.of(), List.of(), units);
    }

    /**
     * Create the test.
     */
    BoardTest()
    {
        super();
    }

    /**
     * Test that the board of the game is read whole, each component on a footprint of the board.
     */
    @Test
    void testLoadGameBoard()
    {
        final Board board = BoardLoader.load(Game.createResources(), "radio");

        assertEquals("radio", board.name());
        assertEquals(48, board.width());
        assertEquals(32, board.height());
        assertEquals(61, board.footprints().size());
        assertEquals(96, board.traces().size());
        assertFalse(board.placements().isEmpty());
        assertEquals(List.of("BT1", "J1"), board.sources().stream().map(Source::id).toList());
        assertEquals(6, board.units().size());
        for (final Placement placement : board.placements())
        {
            assertTrue(board.footprints().contains(placement.footprint()), placement.part());
        }
        for (final Footprint footprint : board.footprints())
        {
            assertTrue(footprint.x() >= 0 && footprint.x() + footprint.width() <= board.width(), footprint.id());
            assertTrue(footprint.y() >= 0 && footprint.y() + footprint.height() <= board.height(), footprint.id());
        }
    }

    /**
     * Test the sizes of the footprints, a turned one lying the other way.
     * 
     * @throws IOException If the file cannot be written.
     */
    @Test
    void testFootprints() throws IOException
    {
        final Board board = load("\"footprints\":[{\"id\":\"A\",\"size\":\"small\",\"x\":1,\"y\":2},"
                                 + "{\"id\":\"B\",\"size\":\"small\",\"x\":4,\"y\":2,\"turned\":true},"
                                 + "{\"id\":\"C\",\"size\":\"medium\",\"x\":6,\"y\":2,\"turned\":false},"
                                 + "{\"id\":\"D\",\"size\":\"large\",\"x\":8,\"y\":8}],"
                                 + "\"traces\":[],\"parts\":[{\"footprint\":\"B\",\"part\":\"led\"},"
                                 + "{\"footprint\":\"D\",\"part\":\"microprocessor\",\"side\":\"player\","
                                 + "\"copper\":50}]");

        assertEquals(new Footprint("A", 1, 2, FootprintSize.SMALL, false), board.footprints().get(0));
        assertEquals(new Footprint("B", 4, 2, FootprintSize.SMALL, true), board.footprints().get(1));
        assertEquals(new Footprint("C", 6, 2, FootprintSize.MEDIUM, false), board.footprints().get(2));
        assertEquals(new Footprint("D", 8, 8, FootprintSize.LARGE, false), board.footprints().get(3));
        assertEquals(4.5, board.footprints().get(1).getCenterX(), PRECISION);
        assertEquals(3.0, board.footprints().get(1).getCenterY(), PRECISION);
        assertEquals(List.of(new Placement(board.footprints().get(1), "led", null, 0),
                             new Placement(board.footprints().get(3), "microprocessor", Side.PLAYER, 50)),
                     board.placements());
    }

    /**
     * Test that the sources and the units are read, and that a file without them has none.
     * 
     * @throws IOException If the file cannot be written.
     */
    @Test
    void testSourcesAndUnits() throws IOException
    {
        final String empty = "\"footprints\":[],\"traces\":[],\"parts\":[]";
        final Board board = load(empty + ",\"sources\":[{\"id\":\"S\",\"x\":2.5,\"y\":3}],"
                                 + "\"units\":[{\"kind\":\"solderer\",\"x\":4,\"y\":5},"
                                 + "{\"kind\":\"smelter\",\"side\":\"opponent\",\"x\":6,\"y\":7}]");

        assertEquals(List.of(new Source("S", 2.5, 3.0)), board.sources());
        assertEquals(List.of(new UnitStart("solderer", Side.PLAYER, 4, 5), new UnitStart("smelter", Side.OPPONENT, 6, 7)),
                     board.units());

        final Board without = load(empty);

        assertTrue(without.sources().isEmpty());
        assertTrue(without.units().isEmpty());
    }

    /**
     * Test that an invalid board file is refused.
     */
    @Test
    void testInvalid()
    {
        final String empty = "\"footprints\":[],\"traces\":[],\"parts\":[]";
        final String footprint = "{\"id\":\"A\",\"size\":\"small\",\"x\":1,\"y\":2}";

        assertThrows(DefinitionException.class, () -> loadFile("{\"format\":\"other\",\"version\":1," + empty + "}"));
        assertThrows(DefinitionException.class,
                     () -> loadFile("{\"format\":\"game.board\",\"version\":2," + empty + "}"));
        assertThrows(DefinitionException.class,
                     () -> load("\"footprints\":[{\"id\":\"A\",\"size\":\"huge\",\"x\":1,\"y\":2}],"
                                + "\"traces\":[],\"parts\":[]"));
        assertThrows(DefinitionException.class,
                     () -> load("\"footprints\":[" + footprint + "," + footprint + "],\"traces\":[],\"parts\":[]"));
        assertThrows(DefinitionException.class,
                     () -> load("\"footprints\":[],\"traces\":[],\"parts\":[{\"footprint\":\"A\",\"part\":\"led\"}]"));
        assertThrows(DefinitionException.class,
                     () -> load("\"footprints\":[],\"traces\":[{\"width\":0.2,\"points\":[1,2,3]}],\"parts\":[]"));
        assertThrows(IllegalArgumentException.class, () -> createEmpty(0, 1, List.of()));
        assertThrows(IllegalArgumentException.class, () -> createEmpty(1, 0, List.of()));
        for (final UnitStart out : List.of(new UnitStart("a", Side.PLAYER, -1, 0),
                                           new UnitStart("a", Side.PLAYER, 1, 0),
                                           new UnitStart("a", Side.PLAYER, 0, -1),
                                           new UnitStart("a", Side.PLAYER, 0, 1)))
        {
            final List<UnitStart> units = List.of(out);
            assertThrows(IllegalArgumentException.class, () -> createEmpty(1, 1, units));
        }
        final Footprint alone = new Footprint("A", 1, 2, FootprintSize.SMALL, false);
        assertThrows(IllegalArgumentException.class, () -> new Placement(alone, "led", null, -1));
        assertThrows(IllegalArgumentException.class, () -> new Trace(1.0, new double[] {1.0, 2.0}));
    }

    /**
     * Test the place of a point along a trace, kept between its ends.
     * 
     * @throws IOException If the file cannot be written.
     */
    @Test
    void testTrace() throws IOException
    {
        final Trace trace = load("\"footprints\":[],\"traces\":[{\"width\":0.5,\"points\":[1,1,4,1,4,5]}],"
                                 + "\"parts\":[]").traces().get(0);

        assertEquals(0.5, trace.getWidth(), PRECISION);
        assertEquals(7.0, trace.getLength(), PRECISION);
        assertEquals(1.0, trace.getX(-1.0), PRECISION);
        assertEquals(1.0, trace.getY(0.0), PRECISION);
        assertEquals(2.5, trace.getX(1.5), PRECISION);
        assertEquals(1.0, trace.getY(1.5), PRECISION);
        assertEquals(4.0, trace.getX(5.0), PRECISION);
        assertEquals(3.0, trace.getY(5.0), PRECISION);
        assertEquals(4.0, trace.getX(9.0), PRECISION);
        assertEquals(5.0, trace.getY(9.0), PRECISION);
    }

    /**
     * Test the constructor of the loader.
     * 
     * @throws ReflectiveOperationException If the constructor is not found.
     */
    @Test
    void testConstructorPrivate() throws ReflectiveOperationException
    {
        final Constructor<BoardLoader> constructor = BoardLoader.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final InvocationTargetException exception = assertThrows(InvocationTargetException.class,
                                                                 constructor::newInstance);
        assertInstanceOf(UnsupportedOperationException.class, exception.getCause());
    }

    /**
     * Test the large board: 2.5 times the cells of the small one, and for each player a second source with a free
     * large footprint beside it.
     */
    @Test
    void testLoadLargeBoard()
    {
        final Board board = BoardLoader.load(Game.createResources(), "console");

        assertEquals(80, board.width());
        assertEquals(48, board.height());
        assertEquals(4, board.sources().size());
        assertEquals(2,
                     board.placements().stream().filter(placement -> "transformer".equals(placement.part())).count());
        for (final String id : List.of("T3", "T4"))
        {
            final Footprint free = board.footprints()
                                        .stream()
                                        .filter(footprint -> footprint.id().equals(id))
                                        .findFirst()
                                        .orElseThrow();

            assertEquals(FootprintSize.LARGE, free.size());
            assertTrue(board.placements().stream().noneMatch(placement -> placement.footprint().equals(free)));
        }
    }

    /**
     * Test that the boards of the game give each player the same: what one has, the other has it turned by half a turn
     * around the center of the board.
     */
    @Test
    void testGameBoardFair()
    {
        for (final String name : Menu.BOARDS)
        {
            checkFair(BoardLoader.load(Game.createResources(), name));
        }
    }

    /**
     * Check that a board is the same once it is turned by half a turn.
     * 
     * @param board The board.
     */
    private static void checkFair(Board board)
    {
        for (final UnitStart unit : board.units())
        {
            assertTrue(board.units().contains(new UnitStart(unit.kind(),
                                                            unit.side().getOther(),
                                                            board.width() - 1 - unit.x(),
                                                            board.height() - 1 - unit.y())),
                       unit.toString());
        }
        for (final Placement placement : board.placements())
        {
            if (placement.side() != null || placement.copper() > 0)
            {
                final Side other = placement.side() == null ? null : placement.side().getOther();
                assertTrue(board.placements()
                                .stream()
                                .anyMatch(twin -> twin.part().equals(placement.part())
                                                  && twin.side() == other
                                                  && twin.copper() == placement.copper()
                                                  && isTurned(board, placement.footprint(), twin.footprint())),
                           placement.toString());
            }
        }
        for (final Footprint footprint : board.footprints())
        {
            assertTrue(board.footprints()
                            .stream()
                            .anyMatch(twin -> twin.size() == footprint.size() && isTurned(board, footprint, twin)),
                       footprint.toString());
        }
        assertFalse(board.ambience().humid().isEmpty());
        assertFalse(board.ambience().lit().isEmpty());
        checkFair(board, board.ambience().humid());
        checkFair(board, board.ambience().lit());
    }

    /**
     * Check that the zones of a board are at the same places once it is turned by half a turn.
     * 
     * @param board The board.
     * @param zones The zones.
     */
    private static void checkFair(Board board, List<Zone> zones)
    {
        for (final Zone zone : zones)
        {
            final Zone twin = new Zone(board.width() - zone.x(), board.height() - zone.y(), zone.radius());

            assertTrue(zones.contains(twin), zone.toString());
        }
    }

    /**
     * Test that the humid and the lit zones are read, that a file without them has none, and the depth of a place.
     * 
     * @throws IOException If the file cannot be written.
     */
    @Test
    void testZones() throws IOException
    {
        final String empty = "\"footprints\":[],\"traces\":[],\"parts\":[]";
        final Ambience read = load(empty + ",\"humid\":[{\"x\":4.5,\"y\":3,\"radius\":2}],"
                                   + "\"lit\":[{\"x\":1,\"y\":2,\"radius\":1.5}]").ambience();
        final Zone humid = new Zone(4.5, 3.0, 2.0);

        assertEquals(List.of(humid), read.humid());
        assertEquals(List.of(new Zone(1.0, 2.0, 1.5)), read.lit());
        assertEquals(Ambience.NONE, load(empty).ambience());
        assertEquals(2.0, humid.getDepth(4.5, 3.0), PRECISION);
        assertEquals(0.0, humid.getDepth(6.5, 3.0), PRECISION);
        assertEquals(-3.0, humid.getDepth(4.5, 8.0), PRECISION);
        assertThrows(IllegalArgumentException.class, () -> new Zone(1.0, 1.0, 0.0));
    }

    /**
     * Check if a footprint is at the place of another one turned by half a turn around the center of a board.
     * 
     * @param board The board.
     * @param first The first footprint.
     * @param second The second footprint.
     * @return <code>true</code> if it is, within a cell and a half.
     */
    private static boolean isTurned(Board board, Footprint first, Footprint second)
    {
        return Math.abs(first.getCenterX() + second.getCenterX() - board.width()) <= 1.5
               && Math.abs(first.getCenterY() + second.getCenterY() - board.height()) <= 1.5;
    }
}
