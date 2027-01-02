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

/**
 * Draws a tip: a case of the interface with a name lit as the displays, what it does, its facts, and in the color of
 * the alerts why it cannot be ordered now. It stands under what it is about, or over it without the room, inside the
 * frame.
 */
final class TipPainter
{
    /** Height of the letters, in reference pixels. */
    static final double LETTERS = 12.0;
    /** Color of the facts. */
    private static final int FACTS = 0xFF9AA2AA;
    /** Distance from the top of a line to the one of the next, in reference pixels. */
    private static final double LINE = 19.0;
    /** Space around the lines, the border of the case included, in reference pixels. */
    private static final double AROUND = Display.BORDER + 8.0;
    /** Space kept from what the tip is about and from the edges of the frame, in reference pixels. */
    private static final double GAP = 8.0;
    /** Space around the name of a key, in reference pixels. */
    private static final double KEY_AROUND = 4.0;
    /** Width of the line around a key, in reference pixels. */
    private static final double KEY_LINE = 1.5;

    /** The painter of the case. */
    private final Display display;
    /** The shapes. */
    private final Shapes shapes;
    /** The font. */
    private final StrokeFont font;
    /** The color of the name. */
    private final int lit;

    /**
     * Create the painter.
     * 
     * @param textures The textures, with the shapes and the font.
     * @param lit The color of the lit segments.
     */
    TipPainter(BoardTextures textures, int lit)
    {
        super();
        this.lit = lit;
        shapes = textures.getShapes();
        font = textures.getFont();
        display = new Display(textures, shapes, Hud.LAYER);
    }

    /**
     * Add a tip to the commands, which have no viewport.
     * 
     * @param commands The commands of the frame.
     * @param view The view, for the size of the frame.
     * @param text The lines that do not change.
     * @param key The name of the key that does the same, <code>null</code> for none.
     * @param refusal Why it cannot be ordered now, <code>null</code> if it can.
     * @param left The left of the tip where the frame has the room, in pixels.
     * @param top Its top, in pixels.
     * @param bottom Its bottom, in pixels.
     */
    void render(CommandBuffer commands,
                BoardView view,
                TipText text,
                String key,
                String refusal,
                double left,
                double top,
                double bottom)
    {
        final double unit = Math.max(1, view.getFrameHeight()) / (double) BoardView.REFERENCE_HEIGHT;
        final double wanted = getWidth(text, key, refusal);
        final double most = view.getFrameWidth() / unit - 2.0 * GAP;
        // On a frame too narrow for the longest line, the whole tip gets smaller.
        final double scale = unit * Math.min(1.0, most / wanted);
        final double width = wanted * scale;
        final double height = getHeight(text, refusal) * scale;
        final double gap = GAP * unit;
        final double x = Math.max(gap, Math.min(view.getFrameWidth() - gap - width, left));
        final boolean under = bottom + gap + height + gap <= view.getFrameHeight();
        final double y = Math.max(gap, under ? bottom + gap : top - gap - height);
        display.renderCase(commands, x, y, width, height, scale);

        final double textX = x + AROUND * scale;
        double line = y + AROUND * scale;
        write(commands, text.name(), lit, textX, line, scale);
        if (key != null)
        {
            final double keyWidth = getKeyWidth(key, LETTERS);
            renderKey(commands, key, x + width - (AROUND + keyWidth) * scale, line, LETTERS, scale);
        }
        line += LINE * scale;
        write(commands, text.role(), Display.PRINTED, textX, line, scale);
        if (text.facts() != null)
        {
            line += LINE * scale;
            write(commands, text.facts(), FACTS, textX, line, scale);
        }
        if (refusal != null)
        {
            line += LINE * scale;
            write(commands, refusal, Display.ALERT, textX, line, scale);
        }
    }

    /**
     * Get the width of a key with its border.
     * 
     * @param key The name of the key.
     * @param letters The height of its letters, in reference pixels.
     * @return The width in reference pixels.
     */
    double getKeyWidth(String key, double letters)
    {
        return font.getWidth(key, letters) + 2.0 * KEY_AROUND;
    }

    /**
     * Add the name of a key in its border, over and under which it goes past the letters.
     * 
     * @param commands The commands of the frame.
     * @param key The name of the key.
     * @param x The left of the border, in pixels.
     * @param y The top of the letters, in pixels.
     * @param letters The height of the letters, in reference pixels.
     * @param scale Pixels of the frame per reference pixel.
     */
    void renderKey(CommandBuffer commands, String key, double x, double y, double letters, double scale)
    {
        final double around = KEY_AROUND * scale;
        final double width = getKeyWidth(key, letters) * scale;
        final double height = letters * scale + 2.0 * around;
        display.fill(commands, Display.WINDOW, x, y - around, width, height);
        shapes.color(Display.PRINTED)
              .width((float) (KEY_LINE * scale))
              .rectangle(commands, (float) x, (float) (y - around), (float) width, (float) height);
        font.draw(commands, shapes, key, x + around, y, letters * scale);
    }

    /**
     * Get the width of a tip.
     * 
     * @param text The lines that do not change.
     * @param key The name of the key, <code>null</code> for none.
     * @param refusal Why it cannot be ordered now, <code>null</code> if it can.
     * @return The width in reference pixels.
     */
    double getWidth(TipText text, String key, String refusal)
    {
        final double side = key == null ? 0.0 : 2.0 * GAP + getKeyWidth(key, LETTERS);
        double widest = Math.max(font.getWidth(text.name(), LETTERS) + side, font.getWidth(text.role(), LETTERS));
        if (text.facts() != null)
        {
            widest = Math.max(widest, font.getWidth(text.facts(), LETTERS));
        }
        if (refusal != null)
        {
            widest = Math.max(widest, font.getWidth(refusal, LETTERS));
        }
        return widest + 2.0 * AROUND;
    }

    /**
     * Get the height of a tip.
     * 
     * @param text The lines that do not change.
     * @param refusal Why it cannot be ordered now, <code>null</code> if it can.
     * @return The height in reference pixels.
     */
    private static double getHeight(TipText text, String refusal)
    {
        final int more = (text.facts() == null ? 0 : 1) + (refusal == null ? 0 : 1);
        return 2.0 * AROUND + LETTERS + (1 + more) * LINE;
    }

    /**
     * Write a line.
     * 
     * @param commands The commands of the frame.
     * @param text The text.
     * @param color Its color.
     * @param x Its left, in pixels.
     * @param y The top of its letters, in pixels.
     * @param scale Pixels of the frame per reference pixel.
     */
    private void write(CommandBuffer commands, String text, int color, double x, double y, double scale)
    {
        shapes.color(color);
        font.draw(commands, shapes, text, x, y, LETTERS * scale);
    }
}
