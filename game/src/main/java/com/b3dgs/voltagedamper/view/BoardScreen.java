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

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.Pulses;
import com.b3dgs.voltagedamper.effect.Shaders;
import com.b3dgs.voltagedamper.world.World;

/**
 * What a board shows on the frame, with what it holds of the renderer: the board under its view with its
 * units and the field of power, then the interface.
 * Its owner closes it.
 */
public final class BoardScreen implements AutoCloseable
{
    /** The textures. */
    private final BoardTextures textures;
    /** The painter of the board. */
    private final BoardPainter painter;
    /** The painter of the field of power. */
    private final FieldPainter field;
    /** The painter of the units. */
    private final UnitPainter units;
    /** The painter of what is built and extracted. */
    private final SitePainter sites;
    /** The interface. */
    private final Hud hud;
    /** The painter of what the player spends and orders. */
    private final OrderPainter orders;
    /** What draws the menus. */
    private final MenuPanel panel;

    /**
     * Load the pictures of a board. A failure releases what was loaded.
     * 
     * @param resources The game resources.
     * @param store The store of the renderer.
     * @param board The board.
     * @param world The match played on it.
     * @param theme The theme of its colors.
     * @param strings The texts.
     * @throws com.b3dgs.lionengine.DefinitionException If a file is invalid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file cannot be read.
     */
    public BoardScreen(Resources resources, TextureStore store, Board board, World world, Theme theme,
                       StringTable strings)
    {
        super();
        textures = new BoardTextures(resources, store, board, theme.name());
        painter = new BoardPainter(board, world, textures, textures.getShapes(), theme);
        field = new FieldPainter(board, world, store, textures.getShapes());
        units = new UnitPainter(world, textures, textures.getShapes());
        sites = new SitePainter(world, textures, theme);
        hud = new Hud(board, world, textures, textures.getShapes(), theme);
        orders = new OrderPainter(world, textures, strings, hud.getResetButton(), theme);
        panel = MenuPanel.create(textures, theme);
    }

    /**
     * Get the interface.
     * 
     * @return The interface.
     */
    public Hud getHud()
    {
        return hud;
    }

    /**
     * Get what draws the menus.
     * 
     * @return What draws them, until the pictures are released.
     */
    public MenuPanel getPanel()
    {
        return panel;
    }

    /**
     * Add the board to the commands, then the interface.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param pulses The pulses of current.
     * @param marks What the player points at.
     * @param shaders The shaders of the game.
     * @param time The simulated time, in seconds.
     * @param played <code>true</code> if the player plays the match, <code>false</code> for the board alone.
     */
    public void render(CommandBuffer commands,
                       BoardView view,
                       Pulses pulses,
                       Marks marks,
                       Shaders shaders,
                       double time,
                       boolean played)
    {
        commands.setViewport(view.getViewport());
        painter.render(commands, view, pulses, shaders, time);
        sites.render(commands, view, marks, shaders, time);
        units.render(commands, view, marks, time);
        field.render(commands, view, time);
        shaders.bloom(commands, BoardPainter.LAYER_GLOW);
        commands.resetViewport();
        if (played)
        {
            hud.render(commands, view);
            orders.render(commands, view, marks, time);
        }
    }

    /**
     * Release the pictures.
     */
    @Override
    public void close()
    {
        field.close();
        textures.close();
    }
}
