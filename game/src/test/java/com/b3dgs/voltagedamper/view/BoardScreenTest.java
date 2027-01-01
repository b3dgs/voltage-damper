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
package com.b3dgs.voltagedamper.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.RenderStage;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.voltagedamper.Game;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.BoardLoader;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.FootprintSize;
import com.b3dgs.voltagedamper.board.Placement;
import com.b3dgs.voltagedamper.board.Pulses;
import com.b3dgs.voltagedamper.board.UnitStart;
import com.b3dgs.voltagedamper.effect.Effects;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.strings.Strings;
import com.b3dgs.voltagedamper.world.Breaker;
import com.b3dgs.voltagedamper.world.World;

/**
 * Test {@link BoardScreen}, {@link BoardTextures}, {@link BoardPainter}, {@link FieldPainter}, {@link UnitPainter} and
 * {@link Hud}.
 */
final class BoardScreenTest
{
    /** The theme of the tests, the default one of the game. */
    private static final Theme THEME = new Theme("green", 0x0D5238, 0x1B1F26, 0x747C88, 0xFFF4E0, 0xFFB040, 0x50E0FF,
                                                 0xD6AC4A, 0xFF9A1E);
    /** Precision of a place. */
    private static final double PRECISION = 1.0E-6;
    /**
     * The textures of the board of the game: 6 squares and their relief, the map, the sheet, its
     * relief, its shadows, the glow, the noise, and the one of the shapes.
     */
    private static final int TEXTURES = 19;

    /** The number of entries of a shadow. */
    private static final int SHADOWS = 3;

    /** The game resources. */
    private final Resources resources = Game.createResources();
    /** The texts. */
    private final StringTable strings = Strings.load(resources, Strings.REFERENCE);
    /** The board of the game. */
    private final Board board = BoardLoader.load(resources, "radio");
    /** The match. */
    private final World world = new World(board);
    /** What the player points at. */
    private final Marks marks = new Marks();
    /** The shaders of the game. */
    private final Effects effects = Effects.register(new RecordingBackend());
    /** The store. */
    private final CountingStore store = new CountingStore();

    /**
     * Create the test.
     */
    BoardScreenTest()
    {
        super();
    }

    /**
     * Test that the textures of the board are loaded once and released once.
     */
    @Test
    void testTexturesReleased()
    {
        final BoardTextures textures = new BoardTextures(resources, store, board, THEME.name());

        assertEquals(TEXTURES, store.getCreated());
        assertEquals(TEXTURES, store.getAlive());
        assertEquals(3, textures.getColumns());
        assertEquals(2, textures.getRows());
        assertEquals(new PartPicture(0, 0, 160, 96, 10), textures.getPart("resistor"));
        assertThrows(DefinitionException.class, () -> textures.getPart("valve"));

        textures.close();
        textures.close();

        assertEquals(0, store.getAlive());
    }

    /**
     * Test that a loading that fails half way releases what it created, for the textures and for the whole screen.
     */
    @Test
    void testFailedLoadingReleases()
    {
        store.failAt(5);

        final String theme = THEME.name();

        assertThrows(IllegalStateException.class, () -> new BoardTextures(resources, store, board, theme));
        assertEquals(4, store.getCreated());
        assertEquals(0, store.getAlive());

        store.failAt(4 + 1 + 3);

        assertThrows(IllegalStateException.class, () -> new BoardScreen(resources, store, board, world, THEME, THEME, strings));
        assertEquals(0, store.getAlive());

        final Board unknown = new Board("unknown", 16, 16, List.of(), List.of(), List.of(), List.of(), List.of());
        store.failAt(0);

        assertThrows(ResourceException.class, () -> new BoardScreen(resources, store, unknown, world, THEME, THEME, strings));
        assertEquals(0, store.getAlive());

        final Footprint footprint = new Footprint("A", 1, 1, FootprintSize.SMALL, false);
        final Board valve = new Board("radio",
                                      48,
                                      32,
                                      List.of(footprint),
                                      List.of(),
                                      List.of(new Placement(footprint, "valve", false, 0)),
                                      List.of(),
                                      List.of());

        final World valves = new World(valve);

        assertThrows(DefinitionException.class, () -> new BoardScreen(resources, store, valve, valves, THEME, THEME, strings));
        assertEquals(0, store.getAlive());
    }

    /**
     * Test what the screen draws: the board and its components under the viewport of the view, lit, the pulses
     * glowing over the lights, and the interface without viewport over everything.
     */
    @Test
    void testRender()
    {
        final BoardView view = new BoardView(board.width(), board.height());
        view.resize(1280, 720);
        final Pulses pulses = new Pulses(board);
        final CommandBuffer commands = new CommandBuffer(1280, 720, 8192);
        final RenderCommand command = new RenderCommand();
        try (BoardScreen screen = new BoardScreen(resources, store, board, world, THEME, THEME, strings))
        {
            screen.render(commands, view, pulses, marks, effects, 1.0);

            int squares = 0;
            int parts = 0;
            int glows = 0;
            int hud = 0;
            for (int i = 0; i < commands.size(); i++)
            {
                commands.read(i, command);
                final boolean zoomed = command.getViewportZoom() == view.getViewport().zoom();
                if (command.getNormalMap() != CommandBuffer.NO_NORMAL_MAP
                    && command.getLayer() == BoardPainter.LAYER_BOARD)
                {
                    squares++;
                    assertTrue(zoomed);
                }
                else if (command.getLayer() == BoardPainter.LAYER_PARTS)
                {
                    parts++;
                    assertTrue(zoomed);
                }
                else if (command.getLayer() == BoardPainter.LAYER_GLOW)
                {
                    glows++;
                    assertTrue(zoomed);
                }
                else if (command.getLayer() == Hud.LAYER)
                {
                    hud++;
                    assertFalse(zoomed);
                }
            }
            assertEquals(6, squares);
            assertEquals(board.placements().size(), parts);
            assertTrue(glows > 0);
            assertTrue(hud > 0);
            assertEquals(2, commands.getStageCount());

            final Hud interfaceOfBoard = screen.getHud();
            interfaceOfBoard.resize(1280, 720);

            assertTrue(interfaceOfBoard.isOnMap(19.0, 573.0));
            assertTrue(interfaceOfBoard.isOnMap(210.0, 700.0));
            assertFalse(interfaceOfBoard.isOnMap(18.0, 600.0));
            assertFalse(interfaceOfBoard.isOnMap(212.0, 600.0));
            assertFalse(interfaceOfBoard.isOnMap(100.0, 572.0));
            assertFalse(interfaceOfBoard.isOnMap(100.0, 702.0));
            assertEquals(0.0, interfaceOfBoard.toCellX(19.0), PRECISION);
            assertEquals(24.0, interfaceOfBoard.toCellX(115.0), PRECISION);
            assertEquals(32.0, interfaceOfBoard.toCellY(573.0), PRECISION);
            assertEquals(16.0, interfaceOfBoard.toCellY(637.0), PRECISION);
        }
        assertEquals(0, store.getAlive());
        assertEquals(new Viewport(0, 0, 1280, 720, 0.5F), view.getViewport());
    }

    /**
     * Test that the shadows go away from the lamp, at most as far as the height of what throws them allows.
     */
    @Test
    void testShadows()
    {
        final BoardView view = new BoardView(board.width(), board.height());
        view.resize(1280, 720);
        final CommandBuffer commands = new CommandBuffer(1280, 720, 8192);
        final RenderCommand command = new RenderCommand();
        try (BoardTextures textures = new BoardTextures(resources, store, board, THEME.name()))
        {
            final Lamp lamp = new Lamp();
            lamp.move(view, 0.0);
            new ShadowPainter(world, textures, lamp).renderUnits(commands, view);

            assertEquals(SHADOWS * world.getUnitCount(), commands.size());

            for (int i = 0; i < commands.size(); i++)
            {
                commands.read(i, command);
                final double unitX = view.toViewX(world.getUnit(i / SHADOWS).getX());

                assertEquals(BlendMode.MULTIPLY, command.getBlend());
                assertTrue(unitX < lamp.getX());
                assertTrue(command.getX() < unitX);
                assertTrue(unitX - command.getX() <= 2.0 * textures.getPart("solderer").rise());
            }
        }
    }

    /**
     * Test the lights: the lamp first, which nothing stops, then the small ones, one more for a unit at work, and that
     * only high components and units stop them.
     */
    @Test
    void testLights()
    {
        final BoardView view = new BoardView(board.width(), board.height());
        view.resize(1280, 720);
        final RenderStage stage = new RenderStage();
        try (BoardTextures textures = new BoardTextures(resources, store, board, THEME.name()))
        {
            final Lamp lamp = new Lamp();
            lamp.move(view, 1.0);
            final LightPainter painter = new LightPainter(world, textures, THEME, lamp);
            final CommandBuffer before = new CommandBuffer(1280, 720, 16);
            painter.render(before, view, new Pulses(board), 1.0);
            before.readStage(0, stage);

            assertEquals((float) lamp.getX(), stage.getLightX(0));
            assertFalse(stage.isLightShadowed(0));
            assertTrue(stage.getOccluderCount() > world.getUnitCount());
            assertTrue(stage.getOccluderCount() < board.placements().size());

            final int lights = stage.getLightCount();

            assertTrue(world.work(2, world.getGrid().find(24.0, 16.0, 0.0)));
            for (int i = 0; i < 3 * Game.RATE; i++)
            {
                world.update(1.0 / Game.RATE);
            }
            final CommandBuffer after = new CommandBuffer(1280, 720, 16);
            painter.render(after, view, new Pulses(board), 1.0);
            after.readStage(0, stage);

            assertEquals(lights + 1, stage.getLightCount());
        }
    }

    /**
     * Count the commands of a layer in a frame.
     * 
     * @param screen The screen.
     * @param layer The layer.
     * @return The count.
     */
    private int count(BoardScreen screen, int layer)
    {
        final BoardView view = new BoardView(board.width(), board.height());
        view.resize(1280, 720);
        final CommandBuffer commands = new CommandBuffer(1280, 720, 8192);
        final RenderCommand command = new RenderCommand();
        screen.render(commands, view, new Pulses(board), marks, effects, 1.0);
        int count = 0;
        for (int i = 0; i < commands.size(); i++)
        {
            commands.read(i, command);
            if (command.getLayer() == layer)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Test that the picture of the dark is made again only when the grid changes, the one before released, and that
     * a larger field has more current to show.
     */
    @Test
    void testField()
    {
        try (BoardScreen screen = new BoardScreen(resources, store, board, world, THEME, THEME, strings))
        {
            final int glows = count(screen, BoardPainter.LAYER_GLOW);
            count(screen, BoardPainter.LAYER_GLOW);

            assertEquals(1, count(screen, BoardPainter.LAYER_FIELD));
            assertEquals(TEXTURES + 1, store.getCreated());

            final PowerGrid grid = world.getGrid();
            grid.place(grid.find(20.5, 20.0, 0.0), ComponentKind.RELAY);

            assertTrue(count(screen, BoardPainter.LAYER_GLOW) > glows);
            assertEquals(TEXTURES + 2, store.getCreated());
            assertEquals(TEXTURES + 1, store.getAlive());
        }
        assertEquals(0, store.getAlive());
    }

    /**
     * Test that the units are drawn, and what the player points at only while there is something to show: the
     * selection, the path, the charge of a unit out of the field, the refused order and the cursor.
     */
    @Test
    void testMarks()
    {
        try (BoardScreen screen = new BoardScreen(resources, store, board, world, THEME, THEME, strings))
        {
            assertEquals(3 * (1 + SHADOWS), count(screen, BoardPainter.LAYER_UNITS));
            final int none = count(screen, BoardPainter.LAYER_MARKS);

            marks.select(0);
            final int selected = count(screen, BoardPainter.LAYER_MARKS);

            assertTrue(selected > none);
            assertTrue(world.order(0, 14.5, 29.5));
            assertTrue(count(screen, BoardPainter.LAYER_MARKS) > selected);

            marks.select(World.NONE);
            for (int i = 0; i < 10 * Game.RATE; i++)
            {
                world.update(1.0 / Game.RATE);
            }

            assertEquals(none + 2, count(screen, BoardPainter.LAYER_MARKS));

            for (int i = 0; i < 20 * Game.RATE; i++)
            {
                world.update(1.0 / Game.RATE);
            }

            assertTrue(world.getUnit(0).isDormant());
            assertEquals(none + 2, count(screen, BoardPainter.LAYER_MARKS));

            marks.refuse(10.0, 10.0);

            assertEquals(none + 4, count(screen, BoardPainter.LAYER_MARKS));

            marks.update(Marks.REFUSAL_TIME);

            assertEquals(none + 2, count(screen, BoardPainter.LAYER_MARKS));

            marks.showCursor(10.0, 10.0);

            assertTrue(count(screen, BoardPainter.LAYER_MARKS) > none + 2);

            marks.hideCursor();

            assertEquals(none + 2, count(screen, BoardPainter.LAYER_MARKS));
        }
    }

    /**
     * Test what is drawn of the work: the corners of the free footprints, a component being soldered with its gauge, the
     * light of a unit at work, the copper left, and the ring with its choices and the copper that is missing.
     */
    @Test
    void testOrders()
    {
        try (BoardScreen screen = new BoardScreen(resources, store, board, world, THEME, THEME, strings))
        {
            final int relay = world.getGrid().find(20.5, 20.0, 0.0);
            final int chip = world.getGrid().find(24.0, 16.0, 0.0);
            final int parts = count(screen, BoardPainter.LAYER_PARTS);
            final int hud = count(screen, Hud.LAYER);

            assertTrue(world.build(0, relay, ComponentKind.RELAY));
            assertTrue(world.work(2, chip));
            assertEquals(parts + 1, count(screen, BoardPainter.LAYER_PARTS));

            final int glows = count(screen, BoardPainter.LAYER_GLOW);
            for (int i = 0; i < 3 * Game.RATE; i++)
            {
                world.update(1.0 / Game.RATE);
            }

            assertTrue(world.getUnit(0).isWorking());
            assertTrue(world.getUnit(2).isWorking());
            assertEquals(glows + 2, count(screen, BoardPainter.LAYER_GLOW));
            assertEquals(hud, count(screen, Hud.LAYER), 40.0);

            final BoardView view = new BoardView(board.width(), board.height());
            view.resize(1280, 720);
            world.getGrid().place(world.getGrid().find(36.0, 17.5, 0.0), ComponentKind.RELAY);
            marks.getRing().open(world, world.getGrid().find(41.0, 16.0, 0.0));
            marks.getRing().update(world, view);

            assertEquals(2, marks.getRing().size());
            assertTrue(count(screen, Hud.LAYER) > hud + 100);
        }
        assertEquals(0, store.getAlive());
    }

    /**
     * Test that the board has its pictures in each theme of the game, and that the interface has the button of the
     * themes next to its gauge, at the size of the frame.
     */
    @Test
    void testThemes()
    {
        final List<Theme> themes = Themes.load(resources);
        for (int i = 0; i < themes.size(); i++)
        {
            final Theme theme = themes.get(i);
            final CountingStore counting = new CountingStore();
            try (BoardScreen screen = new BoardScreen(resources, counting, board, world, theme, themes.get(0), strings))
            {
                assertEquals(TEXTURES, counting.getAlive(), theme.name());
                assertTrue(screen.getHud().isOnThemeButton(286.0, 684.0));
                assertFalse(screen.getHud().isOnThemeButton(263.0, 684.0));
                assertFalse(screen.getHud().isOnThemeButton(286.0, 661.0));
                assertFalse(screen.getHud().isOnThemeButton(308.0, 684.0));
                assertFalse(screen.getHud().isOnThemeButton(286.0, 706.0));

                screen.getHud().resize(2560, 1440);

                assertTrue(screen.getHud().isOnThemeButton(572.0, 1368.0));
                assertFalse(screen.getHud().isOnThemeButton(286.0, 684.0));
            }
            assertEquals(0, counting.getAlive());
        }
    }

    /**
     * Test what an overload shows: the lights of what tripped and of what starts again, the life lost, the lights of the
     * fuses, and the button that waits, then resets.
     */
    @Test
    void testOverload()
    {
        final List<UnitStart> units = new ArrayList<>();
        for (int i = 0; i < 400 && units.size() < 30; i++)
        {
            final int x = 3 + i % 15;
            final int y = 6 + i / 15;
            if (world.getGrid().find(x + 0.5, y + 0.5, 0.0) == PowerGrid.NONE && world.getGrid().isInField(x, y))
            {
                units.add(new UnitStart("solderer", x, y));
            }
        }
        final World crowded = new World(new Board(board.name(),
                                                  board.width(),
                                                  board.height(),
                                                  board.footprints(),
                                                  board.traces(),
                                                  board.placements(),
                                                  board.sources(),
                                                  units));
        try (BoardScreen screen = new BoardScreen(resources, store, board, crowded, THEME, THEME, strings))
        {
            final PowerGrid grid = crowded.getGrid();
            grid.place(grid.find(20.5, 20.0, 0.0), ComponentKind.FUSE);
            grid.place(grid.find(36.0, 17.5, 0.0), ComponentKind.RELAY);
            final int hud = count(screen, Hud.LAYER);
            final int marked = count(screen, BoardPainter.LAYER_MARKS);
            final Breaker breaker = crowded.getBreaker();
            final int section = grid.getSection(grid.find(36.0, 17.5, 0.0));

            assertEquals(grid.getSection(grid.find(24.0, 16.0, 0.0)), section);
            assertNotEquals(section, grid.getSection(grid.find(7.0, 16.0, 0.0)));

            for (int i = 0; i < crowded.getUnitCount(); i++)
            {
                crowded.order(i, 7.0, 21.0);
            }
            crowded.update(1.0 / Game.RATE);
            crowded.update(1.0 / Game.RATE);

            assertTrue(breaker.isTripped());
            assertFalse(breaker.isReady());
            assertTrue(count(screen, Hud.LAYER) > hud);
            assertNotEquals(marked, count(screen, BoardPainter.LAYER_MARKS));

            for (int i = 0; i <= Breaker.DARK_TIME * Game.RATE; i++)
            {
                crowded.update(1.0 / Game.RATE);
            }

            assertTrue(breaker.isReady());
            assertTrue(count(screen, Hud.LAYER) > hud);
            assertTrue(crowded.reset());
            assertTrue(count(screen, BoardPainter.LAYER_GLOW) > 0);

            crowded.update(1.0 / Game.RATE);

            assertTrue(breaker.isStarting(grid.find(36.0, 17.5, 0.0)));
            assertTrue(count(screen, BoardPainter.LAYER_GLOW) > 0);
        }
        assertEquals(0, store.getAlive());
    }
}
