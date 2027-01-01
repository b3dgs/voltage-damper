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

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.world.World;

/**
 * Draws the fields of power: the board is darker out of the one of the player, and a line of current runs along the
 * edge of the one of each player. What is drawn is computed again only when the grid changes.
 */
final class FieldPainter implements AutoCloseable
{
    /** Pixels per cell of the picture of the dark. */
    private static final int SCALE = 8;
    /** Opacity of the dark out of the field, from 0 to 255. */
    private static final double DARK_ALPHA = 150.0;
    /** Color of the dark, without its opacity. */
    private static final int DARK_COLOR = 0x04070C;
    /** Width of the change from the light to the dark, in cells. */
    private static final double SOFT = 0.6;
    /** The opacity in a color. */
    private static final int ALPHA_SHIFT = 24;
    /** No texture yet. */
    private static final int NONE = -1;

    /** The board. */
    private final Board board;
    /** The grid of power of the player. */
    private final PowerGrid grid;
    /** The store of the renderer. */
    private final TextureStore store;
    /** The edges of the fields of each player. */
    private final FieldEdge[] edges;
    /** The pixels of the dark. */
    private final int[] pixels;
    /** The picture of the dark. */
    private int dark = NONE;
    /** The changes of the grid what is drawn was computed at. */
    private int changes;

    /**
     * Create the painter.
     * 
     * @param board The board.
     * @param world The match.
     * @param store The store of the renderer.
     * @param shapes The shapes, closed by their owner.
     */
    FieldPainter(Board board, World world, TextureStore store, Shapes shapes)
    {
        super();
        this.board = board;
        this.store = store;
        grid = world.getColony(Side.PLAYER).getGrid();
        final Side[] sides = Side.values();
        edges = new FieldEdge[sides.length];
        for (int i = 0; i < edges.length; i++)
        {
            edges[i] = new FieldEdge(board, world.getColony(sides[i]).getGrid(), shapes, SideColors.get(sides[i]));
        }
        pixels = new int[board.width() * SCALE * board.height() * SCALE];
    }

    /**
     * Add the dark and the edge of the field to the commands, whose viewport is the one of the view.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param time The simulated time, in seconds.
     */
    void render(CommandBuffer commands, BoardView view, double time)
    {
        if (dark == NONE || changes != grid.getChanges())
        {
            changes = grid.getChanges();
            darken();
        }
        final float scale = (float) (BoardView.ART / (double) SCALE);
        commands.add(dark, 0, 0, board.width() * SCALE, board.height() * SCALE)
                .position(view.toViewX(0.0), view.toViewY(board.height()))
                .scale(scale, scale)
                .layer(BoardPainter.LAYER_FIELD);
        for (final FieldEdge edge : edges)
        {
            edge.render(commands, view, time);
        }
    }

    /**
     * Release the picture of the dark.
     */
    @Override
    public void close()
    {
        if (dark != NONE)
        {
            store.release(dark);
            dark = NONE;
        }
    }

    /**
     * Draw the dark again, from the distance of each of its pixels to the nearest field.
     */
    private void darken()
    {
        final int width = board.width() * SCALE;
        final int height = board.height() * SCALE;
        for (int row = 0; row < height; row++)
        {
            final double y = board.height() - (row + 0.5) / SCALE;
            for (int column = 0; column < width; column++)
            {
                final double out = getDistance((column + 0.5) / SCALE, y);
                final int alpha = (int) (DARK_ALPHA * (out > 0.0 ? Math.min(1.0, out / SOFT) : 0.0));
                pixels[row * width + column] = alpha << ALPHA_SHIFT | DARK_COLOR;
            }
        }
        close();
        dark = store.create(width, height, pixels);
    }

    /**
     * Get the distance of a place to the nearest field.
     * 
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @return The distance in cells, below 0 in a field.
     */
    private double getDistance(double x, double y)
    {
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < grid.size(); i++)
        {
            final double radius = grid.getRadius(i);
            if (radius > 0.0)
            {
                final double dx = x - grid.getX(i);
                final double dy = y - grid.getY(i);
                nearest = Math.min(nearest, Math.sqrt(dx * dx + dy * dy) - radius);
            }
        }
        return nearest;
    }
}
