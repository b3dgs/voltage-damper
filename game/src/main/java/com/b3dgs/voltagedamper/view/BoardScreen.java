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
import com.b3dgs.voltagedamper.effect.Effects;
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

    /**
     * Load the pictures of a board. A failure releases what was loaded.
     * 
     * @param resources The game resources.
     * @param store The store of the renderer.
     * @param board The board.
     * @param world The match played on it.
     * @param theme The theme of its colors.
     * @param next The theme the interface offers to change to.
     * @param strings The texts.
     * @throws com.b3dgs.lionengine.DefinitionException If a file is invalid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file cannot be read.
     */
    public BoardScreen(Resources resources, TextureStore store, Board board, World world, Theme theme, Theme next,
                       StringTable strings)
    {
        super();
        textures = new BoardTextures(resources, store, board, theme.name());
        painter = new BoardPainter(board, world, textures, textures.getShapes(), theme);
        field = new FieldPainter(board, world.getGrid(), store, textures.getShapes());
        units = new UnitPainter(world, textures, textures.getShapes());
        sites = new SitePainter(world, textures);
        hud = new Hud(board, world, textures, textures.getShapes(), theme, next);
        orders = new OrderPainter(world, textures, strings, hud.getResetButton(), Theme.opaque(theme.accent()));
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
     * Add the board and the interface to the commands.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param pulses The pulses of current.
     * @param marks What the player points at.
     * @param effects The shaders of the game.
     * @param time The simulated time, in seconds.
     */
    public void render(CommandBuffer commands,
                       BoardView view,
                       Pulses pulses,
                       Marks marks,
                       Effects effects,
                       double time)
    {
        commands.setViewport(view.getViewport());
        painter.render(commands, view, pulses, effects, time);
        sites.render(commands, view, marks, effects, time);
        units.render(commands, view, marks);
        field.render(commands, view, time);
        effects.bloom(commands, BoardPainter.LAYER_GLOW);
        commands.resetViewport();
        hud.render(commands, view);
        orders.render(commands, view, marks, time);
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
