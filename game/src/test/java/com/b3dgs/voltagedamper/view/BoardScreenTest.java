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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.voltagedamper.Game;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.BoardLoader;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.Placement;
import com.b3dgs.voltagedamper.board.Pulses;

/**
 * Test {@link BoardScreen}, {@link BoardTextures}, {@link BoardPainter} and {@link Hud}.
 */
final class BoardScreenTest
{
    /** Precision of a place. */
    private static final double PRECISION = 1.0E-6;
    /** The textures of the board of the game: 6 squares and their relief, the map, the sheet, its relief, the glow, and the one of the shapes. */
    private static final int TEXTURES = 17;

    /** The game resources. */
    private final Resources resources = Game.createResources();
    /** The board of the game. */
    private final Board board = BoardLoader.load(resources, "radio");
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
        final BoardTextures textures = new BoardTextures(resources, store, board);

        assertEquals(TEXTURES, store.getCreated());
        assertEquals(TEXTURES, store.getAlive());
        assertEquals(3, textures.getColumns());
        assertEquals(2, textures.getRows());
        assertEquals(new PartPicture(0, 0, 160, 96), textures.getPart("resistor"));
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

        assertThrows(IllegalStateException.class, () -> new BoardTextures(resources, store, board));
        assertEquals(4, store.getCreated());
        assertEquals(0, store.getAlive());

        store.failAt(4 + 1 + 3);

        assertThrows(IllegalStateException.class, () -> new BoardScreen(resources, store, board));
        assertEquals(0, store.getAlive());

        final Board unknown = new Board("unknown", 16, 16, List.of(), List.of(), List.of());
        store.failAt(0);

        assertThrows(ResourceException.class, () -> new BoardScreen(resources, store, unknown));
        assertEquals(0, store.getAlive());

        final Footprint footprint = new Footprint("A", 1, 1, 2, 1, false);
        final Board valve = new Board("radio",
                                      48,
                                      32,
                                      List.of(footprint),
                                      List.of(),
                                      List.of(new Placement(footprint, "valve")));

        assertThrows(DefinitionException.class, () -> new BoardScreen(resources, store, valve));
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
        final CommandBuffer commands = new CommandBuffer(1280, 720, 2048);
        final RenderCommand command = new RenderCommand();
        try (BoardScreen screen = new BoardScreen(resources, store, board))
        {
            screen.render(commands, view, pulses, 1.0);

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
            assertEquals(1, commands.getStageCount());

            final Hud interfaceOfBoard = screen.getHud();
            interfaceOfBoard.resize(720);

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
}
