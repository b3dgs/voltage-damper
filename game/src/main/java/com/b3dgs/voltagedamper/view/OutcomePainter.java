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
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.strings.Strings;
import com.b3dgs.voltagedamper.world.World;

/**
 * Draws the end of a match across the frame: who won, and how to play again.
 */
final class OutcomePainter
{
    /** Color of the band behind the texts. */
    private static final int BAND = 0xD8101418;
    /** Color of how to play again. */
    private static final int AGAIN = 0xFFE4E9E2;
    /** Height of the band, in reference pixels. */
    private static final double HEIGHT = 132.0;
    /** Top of the band in the frame, in reference pixels. */
    private static final double TOP = 260.0;
    /** Height of a line at the edges of the band, in reference pixels. */
    private static final double LINE = 3.0;
    /** Height of the letters of the outcome, in reference pixels. */
    private static final double LETTERS = 46.0;
    /** Top of these letters in the band, in reference pixels. */
    private static final double LETTERS_TOP = 26.0;
    /** Height of the letters of how to play again, in reference pixels. */
    private static final double SMALL = 15.0;
    /** Top of these letters in the band, in reference pixels. */
    private static final double SMALL_TOP = 94.0;

    /** The match. */
    private final World world;
    /** The shapes. */
    private final Shapes shapes;
    /** The font. */
    private final StrokeFont font;
    /** The text of a victory. */
    private final String victory;
    /** The text of a defeat. */
    private final String defeat;
    /** The text of how to play again. */
    private final String hint;

    /**
     * Create the painter.
     * 
     * @param world The match.
     * @param textures The textures, with the shapes and the font.
     * @param strings The texts.
     */
    OutcomePainter(World world, BoardTextures textures, StringTable strings)
    {
        super();
        this.world = world;
        shapes = textures.getShapes();
        font = textures.getFont();
        victory = strings.get(Strings.VICTORY);
        defeat = strings.get(Strings.DEFEAT);
        hint = strings.get(Strings.AGAIN);
    }

    /**
     * Add the end of the match to the commands, which have no viewport, once it is over.
     * 
     * @param commands The commands of the frame.
     * @param view The view, for the size of the frame.
     */
    void render(CommandBuffer commands, BoardView view)
    {
        final Side winner = world.getWinner();
        if (winner != null)
        {
            final double unit = Math.max(1, view.getFrameHeight()) / (double) BoardView.REFERENCE_HEIGHT;
            final float width = (float) view.getFrameWidth();
            final int color = SideColors.get(winner);
            shapes.layer(Hud.LAYER).blend(BlendMode.NORMAL).color(BAND);
            shapes.fillRectangle(commands, 0.0F, (float) (TOP * unit), width, (float) (HEIGHT * unit));
            shapes.color(color);
            shapes.fillRectangle(commands, 0.0F, (float) (TOP * unit), width, (float) (LINE * unit));
            shapes.fillRectangle(commands, 0.0F, (float) ((TOP + HEIGHT) * unit), width, (float) (LINE * unit));
            final String text = winner == Side.PLAYER ? victory : defeat;
            write(commands, text, width, (TOP + LETTERS_TOP) * unit, LETTERS * unit);
            shapes.color(AGAIN);
            write(commands, hint, width, (TOP + SMALL_TOP) * unit, SMALL * unit);
        }
    }

    /**
     * Write a text in the middle of the frame.
     * 
     * @param commands The commands of the frame.
     * @param text The text.
     * @param width The width of the frame, in pixels.
     * @param y The top of its letters, in pixels.
     * @param size The height of its letters, in pixels.
     */
    private void write(CommandBuffer commands, String text, double width, double y, double size)
    {
        font.draw(commands, shapes, text, (width - font.getWidth(text, size)) / 2.0, y, size);
    }
}
