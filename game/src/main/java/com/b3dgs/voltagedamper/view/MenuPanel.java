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

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;

/**
 * Draws the menus in the look of the interface: a dark window in its case, texts printed on it, and lights in the
 * color of the board. Every size is in pixels of the frame.
 */
public final class MenuPanel
{
    /** Layer of the veil and of the cases, over the interface. */
    public static final int LAYER = Hud.LAYER + 1;
    /** Layer of the rows, over their case. */
    public static final int LAYER_ROWS = LAYER + 1;
    /** Color of the veil over a match that is stopped. */
    private static final int VEIL = 0x90060808;
    /** Color of the veil under the title, lighter: the board there is to be seen. */
    private static final int TITLE_VEIL = 0x50060808;
    /** The most a title takes of the width of the frame, as a share of it. */
    private static final double WIDEST = 0.92;
    /** Size of the arrows at both ends of a value, as a share of its letters. */
    private static final double ARROW = 0.4;
    /** Color of the row under the focus. */
    private static final int FOCUS = 0xFF24272C;
    /** Color of the row that is pressed. */
    private static final int PRESS = 0xFF383C44;
    /** Share of the height of a row that its letters take. */
    private static final double LETTERS = 0.34;
    /** Share of the height of a row that the light at its left takes. */
    private static final double LIGHT = 0.5;
    /** Width of this light, as a share of the height of a row. */
    private static final double LIGHT_WIDTH = 0.1;
    /** Space at both ends of a row, as a share of its height. */
    private static final double INSET = 0.6;
    /** Color of the shade of a title. */
    private static final int SHADE = 0xFF05070A;
    /** Size of the glow of a title around it, as a share of its letters. */
    private static final double GLOW = 3.0;
    /** Distance of the shade of a title, as a share of its letters. */
    private static final double SHADE_SIZE = 0.07;

    /** The shapes. */
    private final Shapes shapes;
    /** The letters. */
    private final StrokeFont font;
    /** What draws the cases. */
    private final Display cases;
    /** What draws the lights of the rows. */
    private final Display lights;
    /** The color of the lights. */
    private final int lit;

    /**
     * Create the painter of a board.
     * 
     * @param textures The textures, with the shapes and the letters.
     * @param theme The theme of the colors.
     * @return The painter.
     */
    static MenuPanel create(BoardTextures textures, Theme theme)
    {
        return new MenuPanel(textures, theme);
    }

    /**
     * Create the painter.
     * 
     * @param textures The textures, with the shapes and the letters.
     * @param theme The theme of the colors.
     */
    private MenuPanel(BoardTextures textures, Theme theme)
    {
        super();
        shapes = textures.getShapes();
        font = textures.getFont();
        cases = new Display(textures, shapes, LAYER);
        lights = new Display(textures, shapes, LAYER_ROWS);
        lit = Theme.opaque(theme.display());
    }

    /**
     * Get where the control of a row starts: the second half of it.
     * 
     * @param x The left of the row.
     * @param width The width of the row.
     * @return The left of the control.
     */
    public static double getControl(double x, double width)
    {
        return x + width / 2.0;
    }

    /**
     * Get the space at both ends of a row.
     * 
     * @param height The height of the row.
     * @return The space.
     */
    public static double getInset(double height)
    {
        return height * INSET;
    }

    /**
     * Darken the whole frame, over a match that is stopped.
     * 
     * @param commands The commands of the frame.
     * @param width The width of the frame.
     * @param height The height of the frame.
     */
    public void renderVeil(CommandBuffer commands, double width, double height)
    {
        cases.fill(commands, VEIL, 0.0, 0.0, width, height);
    }

    /**
     * Darken the whole frame a little, under the title.
     * 
     * @param commands The commands of the frame.
     * @param width The width of the frame.
     * @param height The height of the frame.
     */
    public void renderTitleVeil(CommandBuffer commands, double width, double height)
    {
        cases.fill(commands, TITLE_VEIL, 0.0, 0.0, width, height);
    }

    /**
     * Add the case of a page.
     * 
     * @param commands The commands of the frame.
     * @param x Its left.
     * @param y Its top.
     * @param width Its width.
     * @param height Its height.
     * @param unit Pixels of the frame per reference pixel.
     */
    public void renderCase(CommandBuffer commands, double x, double y, double width, double height, double unit)
    {
        cases.renderCase(commands, x, y, width, height, unit);
    }

    /**
     * Add a title, lit in the color of the board, smaller when it would leave a narrow frame.
     * 
     * @param commands The commands of the frame.
     * @param text The text.
     * @param center The middle of the text and of the frame, horizontally.
     * @param bottom The bottom of its letters.
     * @param letters The height of its letters.
     */
    public void renderTitle(CommandBuffer commands, CharSequence text, double center, double bottom, double letters)
    {
        final double size = letters * Math.min(1.0, 2.0 * center * WIDEST / font.getWidth(text, letters));
        final double y = bottom - size;
        final double width = font.getWidth(text, size);
        final double x = center - width / 2.0;
        final double shade = size * SHADE_SIZE;
        cases.renderGlow(commands, center, y + size / 2.0, width + GLOW * size, GLOW * size, lit);
        shapes.layer(LAYER).blend(BlendMode.NORMAL).color(SHADE);
        font.draw(commands, shapes, text, x + shade, y + shade, size);
        shapes.color(lit);
        font.draw(commands, shapes, text, x, y, size);
    }

    /**
     * Add a row: its light when it has the focus, and its text.
     * 
     * @param commands The commands of the frame.
     * @param text The text.
     * @param x Its left.
     * @param y Its top.
     * @param width Its width.
     * @param height Its height.
     * @param focused <code>true</code> if it has the focus.
     * @param pressed <code>true</code> if it is pressed.
     */
    public void renderRow(CommandBuffer commands,
                          CharSequence text,
                          double x,
                          double y,
                          double width,
                          double height,
                          boolean focused,
                          boolean pressed)
    {
        if (focused || pressed)
        {
            lights.fill(commands, pressed ? PRESS : FOCUS, x, y, width, height);
        }
        final double tall = height * LIGHT;
        final double wide = height * LIGHT_WIDTH;
        lights.renderLight(commands, x + wide, y + (height - tall) / 2.0, wide, tall, lit, focused);
        write(commands, text, x + getInset(height), y, height, focused ? lit : Display.PRINTED);
    }

    /**
     * Add the value of a row, at its right.
     * 
     * @param commands The commands of the frame.
     * @param value The text of the value.
     * @param x The left of the row.
     * @param y The top of the row.
     * @param width The width of the row.
     * @param height The height of the row.
     */
    public void renderValue(CommandBuffer commands,
                            CharSequence value,
                            double x,
                            double y,
                            double width,
                            double height)
    {
        final double size = height * LETTERS;
        final double right = x + width - getInset(height) - size;
        write(commands, value, right - font.getWidth(value, size), y, height, lit);
    }

    /**
     * Add the arrows at both ends of the value of a row, after it: the player can change it.
     * 
     * @param commands The commands of the frame.
     * @param value The text of the value.
     * @param x The left of the row.
     * @param y The top of the row.
     * @param width The width of the row.
     * @param height The height of the row.
     */
    public void renderArrows(CommandBuffer commands,
                             CharSequence value,
                             double x,
                             double y,
                             double width,
                             double height)
    {
        final double size = height * LETTERS;
        final double right = x + width - getInset(height);
        final double left = right - font.getWidth(value, size) - 2.0 * size;
        renderArrow(commands, left, y + height / 2.0, -ARROW * size);
        renderArrow(commands, right, y + height / 2.0, ARROW * size);
    }

    /**
     * Add an arrow, in the color and the width of the last text.
     * 
     * @param commands The commands of the frame.
     * @param x Its point, horizontally.
     * @param y Its point, vertically.
     * @param size Its size, below zero to the left.
     */
    private void renderArrow(CommandBuffer commands, double x, double y, double size)
    {
        shapes.line(commands, (float) (x - size), (float) (y - size), (float) x, (float) y);
        shapes.line(commands, (float) x, (float) y, (float) (x - size), (float) (y + size));
    }

    /**
     * Add the level of a row, a bar of lights in its second half.
     * 
     * @param commands The commands of the frame.
     * @param level The lights that are lit.
     * @param count The count of the lights.
     * @param x The left of the row.
     * @param y The top of the row.
     * @param width The width of the row.
     * @param height The height of the row.
     */
    public void renderLevel(CommandBuffer commands,
                            int level,
                            int count,
                            double x,
                            double y,
                            double width,
                            double height)
    {
        final double left = getControl(x, width);
        final double tall = height * LETTERS;
        lights.renderBar(commands,
                         left,
                         y + (height - tall) / 2.0,
                         x + width - getInset(height) - left,
                         tall,
                         count,
                         level,
                         0,
                         lit);
    }

    /**
     * Write a text in the middle of the height of a row.
     * 
     * @param commands The commands of the frame.
     * @param text The text.
     * @param x The left of the text.
     * @param y The top of the row.
     * @param height The height of the row.
     * @param color The color.
     */
    private void write(CommandBuffer commands, CharSequence text, double x, double y, double height, int color)
    {
        final double size = height * LETTERS;
        shapes.layer(LAYER_ROWS).blend(BlendMode.NORMAL).color(color);
        font.draw(commands, shapes, text, x, y + (height - size) / 2.0, size);
    }
}
