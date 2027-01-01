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

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.ComponentKind;

/**
 * Draws the field of power of the player: the board is darker out of it, and a line of current runs along its edge.
 * The fields that touch are drawn as one. What is drawn is computed again only when the grid changes.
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
    /** Length of a piece of the edge, in cells. */
    private static final double PIECE = 0.5;
    /** A whole turn, in degrees. */
    private static final double TURN = 360.0;
    /** Values of a piece of the edge: its two ends, x then y. */
    private static final int VALUES = 4;
    /** Color of the edge. */
    private static final int EDGE = 0xFF40D8FF;
    /** Width of the line of the edge, in pixels of the pictures. */
    private static final float LINE = 5.0F;
    /** Width of the halo of the edge, in pixels of the pictures. */
    private static final float HALO = 20.0F;
    /** Opacity of the halo. */
    private static final double HALO_ALPHA = 0.18;
    /** Weakest opacity of the line. */
    private static final double LOW = 0.45;
    /** Turn of the current between two pieces of the edge, in degrees. */
    private static final double PHASE = 15.0;
    /** Turn of the current along the edge, in degrees per second. */
    private static final double SPEED = 200.0;
    /** No texture yet. */
    private static final int NONE = -1;

    /** The board. */
    private final Board board;
    /** The grid of power. */
    private final PowerGrid grid;
    /** The store of the renderer. */
    private final TextureStore store;
    /** The shapes. */
    private final Shapes shapes;
    /** The pixels of the dark. */
    private final int[] pixels;
    /** The pieces of the edge, in cells. */
    private final double[] pieces;
    /** The number of pieces of the edge. */
    private int count;
    /** The picture of the dark. */
    private int dark = NONE;
    /** The changes of the grid what is drawn was computed at. */
    private int changes;

    /**
     * Create the painter.
     * 
     * @param board The board.
     * @param grid The grid of power.
     * @param store The store of the renderer.
     * @param shapes The shapes, closed by their owner.
     */
    FieldPainter(Board board, PowerGrid grid, TextureStore store, Shapes shapes)
    {
        super();
        this.board = board;
        this.grid = grid;
        this.store = store;
        this.shapes = shapes;
        pixels = new int[board.width() * SCALE * board.height() * SCALE];
        pieces = new double[grid.size() * getPieces(ComponentKind.TRANSFORMER.getRadius()) * VALUES];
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
            cut();
        }
        final float scale = (float) (BoardView.ART / (double) SCALE);
        commands.add(dark, 0, 0, board.width() * SCALE, board.height() * SCALE)
                .position(view.toViewX(0.0), view.toViewY(board.height()))
                .scale(scale, scale)
                .layer(BoardPainter.LAYER_FIELD);
        shapes.color(EDGE).layer(BoardPainter.LAYER_GLOW).blend(BlendMode.ADDITIVE);
        for (int i = 0; i < count; i++)
        {
            final int piece = i * VALUES;
            final float x1 = view.toViewX(pieces[piece]);
            final float y1 = view.toViewY(pieces[piece + 1]);
            final float x2 = view.toViewX(pieces[piece + 2]);
            final float y2 = view.toViewY(pieces[piece + VALUES - 1]);
            final double wave = (1.0 + Angles.sin(i * PHASE - time * SPEED)) / 2.0;
            shapes.width(HALO).line(commands, x1, y1, x2, y2);
            commands.alpha((float) HALO_ALPHA);
            shapes.width(LINE).line(commands, x1, y1, x2, y2);
            commands.alpha((float) (LOW + (1.0 - LOW) * wave));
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
     * Get the number of pieces of the edge of a field.
     * 
     * @param radius The radius of the field, in cells.
     * @return The count.
     */
    private static int getPieces(double radius)
    {
        return (int) Math.ceil(2.0 * Math.PI * radius / PIECE);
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

    /**
     * Cut the edge in pieces, without those in another field or out of the board.
     */
    private void cut()
    {
        count = 0;
        for (int i = 0; i < grid.size(); i++)
        {
            final double radius = grid.getRadius(i);
            final int parts = getPieces(radius);
            for (int part = 0; part < parts; part++)
            {
                final double x = grid.getX(i) + radius * Angles.cos((part + 0.5) * TURN / parts);
                final double y = grid.getY(i) + radius * Angles.sin((part + 0.5) * TURN / parts);
                final boolean onBoard = x >= 0.0 && x <= board.width() && y >= 0.0 && y <= board.height();
                if (onBoard && !isInAnother(i, x, y))
                {
                    final int piece = count * VALUES;
                    pieces[piece] = grid.getX(i) + radius * Angles.cos(part * TURN / parts);
                    pieces[piece + 1] = grid.getY(i) + radius * Angles.sin(part * TURN / parts);
                    pieces[piece + 2] = grid.getX(i) + radius * Angles.cos((part + 1) * TURN / parts);
                    pieces[piece + VALUES - 1] = grid.getY(i) + radius * Angles.sin((part + 1) * TURN / parts);
                    count++;
                }
            }
        }
    }

    /**
     * Check if a place of the edge of a field is in another one.
     * 
     * @param component The component that gives the field.
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @return <code>true</code> if it is.
     */
    private boolean isInAnother(int component, double x, double y)
    {
        boolean inside = false;
        for (int i = 0; i < grid.size() && !inside; i++)
        {
            final double radius = grid.getRadius(i);
            final double dx = x - grid.getX(i);
            final double dy = y - grid.getY(i);
            inside = i != component && radius > 0.0 && dx * dx + dy * dy < radius * radius;
        }
        return inside;
    }
}
