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

import com.b3dgs.lionengine.graphics.Argb;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;

/**
 * Draws the small displays of light-emitting diodes the interface is made of: a case with its dark window, numbers of
 * seven segments whose unlit segments stay faintly visible, bars of segments, and the lit or printed texts.
 */
final class Display
{
    /** Color of what alerts: a current near the supply, a missing copper, an overload. */
    static final int ALERT = 0xFFFF3A28;
    /** Color of the window of a case. */
    static final int WINDOW = 0xFF0C0A0A;
    /** Color of the texts printed on a window. */
    static final int PRINTED = 0xFFD2D6DA;
    /** Width of the border of a case, in reference pixels. */
    static final double BORDER = 5.0;
    /** Width of a digit, as a share of its height. */
    private static final double DIGIT = 0.56;
    /** Distance from the left of a digit to the left of the next one, as a share of their height. */
    private static final double PITCH = 0.84;
    /** What the top of a digit leans to the right, as a share of its height. */
    private static final double LEAN = 0.09;
    /** Width of a segment, as a share of the height of a digit. */
    private static final double SEGMENT = 0.15;
    /** Opacity of the glow around what is lit. */
    private static final double GLOW_ALPHA = 0.34;
    /** What an unlit segment keeps of the color of a lit one. */
    private static final double UNLIT = 0.16;
    /** What a segment leaves free at its ends, as a share of its width. */
    private static final double END = 0.6;
    /** What the thin tips of a segment take of what it leaves free. */
    private static final double TIP = 0.5;
    /** Share of a bar segment left dark before the next one. */
    private static final double GAP = 0.3;
    /** Base of the digits. */
    private static final int TEN = 10;
    /** The ends of each segment: x then y of both, as shares of the width and the height of a digit. */
    private static final int[][] ENDS = {{0, 0, 2, 0}, {2, 0, 2, 1}, {2, 1, 2, 2}, {0, 2, 2, 2}, {0, 1, 0, 2},
                                         {0, 0, 0, 1}, {0, 1, 2, 1}};
    /** The segments of each figure, one bit each in the order of their ends. */
    private static final int[] FIGURES = {0x3F, 0x06, 0x5B, 0x4F, 0x66, 0x6D, 0x7D, 0x07, 0x7F, 0x6F};
    /** What the rounded corners of a case take on each side, as shares of their radius: across, then along. */
    private static final double[] CORNER = {1.0, 0.0, 0.57, 0.1, 0.29, 0.29, 0.1, 0.57, 0.0, 1.0};
    /** Color of the edge of a case under the light. */
    private static final int CASE_LIGHT = 0xFF6A6E76;
    /** Color of a case. */
    private static final int CASE = 0xFF2A2C31;
    /** Color of the edge of a window in the shade of its case. */
    private static final int CASE_SHADE = 0xFF121315;
    /** Width of the edges of a case, in reference pixels. */
    private static final double EDGE = 1.5;
    /** Radius of the corners of a case, in reference pixels. */
    private static final double RADIUS = 6.0;
    /** Center of the glow, in pixels. */
    private static final float GLOW_CENTER = (float) (BoardTextures.GLOW_SIZE / 2.0);

    /** The textures, with the glow. */
    private final BoardTextures textures;
    /** The shapes. */
    private final Shapes shapes;
    /** The layer. */
    private final int layer;

    /**
     * Get the width of a number.
     * 
     * @param digits The count of its digits.
     * @param size Their height.
     * @return The width, in the unit of the height.
     */
    static double getWidth(int digits, double size)
    {
        return ((digits - 1) * PITCH + DIGIT + LEAN) * size;
    }

    /**
     * Get the largest number some digits can show.
     * 
     * @param digits The count of the digits.
     * @return The number.
     */
    static int getMaximum(int digits)
    {
        int limit = 1;
        for (int i = 0; i < digits; i++)
        {
            limit *= TEN;
        }
        return limit - 1;
    }

    /**
     * Count the segments of a bar that are lit: the one a value has begun is, all of them from the whole.
     * 
     * @param share The value, 1 for the whole.
     * @param count The segments of the bar.
     * @return The segments lit.
     */
    static int getLit(double share, int count)
    {
        final int lit;
        if (share <= 0.0)
        {
            lit = 0;
        }
        else
        {
            lit = share >= 1.0 ? count : (int) (share * count) + 1;
        }
        return lit;
    }

    /**
     * Count the figures of a number.
     * 
     * @param value The number, zero or more.
     * @return The count, 0 for zero.
     */
    private static int countFigures(int value)
    {
        int left = value;
        int count = 0;
        while (left > 0)
        {
            left /= TEN;
            count++;
        }
        return count;
    }

    /**
     * Get the color of an unlit segment.
     * 
     * @param color The color of a lit one.
     * @return The color.
     */
    private static int getUnlit(int color)
    {
        return Argb.OPAQUE | Argb.mix(WINDOW, color, UNLIT);
    }

    /**
     * Create the painter.
     * 
     * @param textures The textures, with the glow.
     * @param shapes The shapes, closed by their owner.
     * @param layer The layer to draw on.
     */
    Display(BoardTextures textures, Shapes shapes, int layer)
    {
        super();
        this.textures = textures;
        this.layer = layer;
        this.shapes = shapes;
    }

    /**
     * Add a case: its edge under the light, its body, and its dark window.
     * 
     * @param commands The commands of the frame.
     * @param x The left of the case, in pixels.
     * @param y The top of the case, in pixels.
     * @param width The width of the case, in pixels.
     * @param height The height of the case, in pixels.
     * @param unit Pixels of the frame per reference pixel.
     */
    void renderCase(CommandBuffer commands, double x, double y, double width, double height, double unit)
    {
        shapes.layer(layer).blend(BlendMode.NORMAL);
        final double edge = EDGE * unit;
        shapes.color(CASE_SHADE);
        fillRounded(commands, x, y, width, height, RADIUS * unit);
        shapes.color(CASE_LIGHT);
        fillRounded(commands, x, y, width, height - edge, RADIUS * unit);
        shapes.color(CASE);
        fillRounded(commands, x, y + edge, width, height - 2.0 * edge, RADIUS * unit);
        final double border = BORDER * unit;
        fill(commands,
             CASE_SHADE,
             x + border - edge,
             y + border - edge,
             width - 2.0 * (border - edge),
             height - 2.0 * (border - edge));
        fill(commands, WINDOW, x + border, y + border, width - 2.0 * border, height - 2.0 * border);
    }

    /**
     * Add a number of seven segments, its digits at the right, the unused ones unlit, over their
     * glow so that the segments keep their color. A number too large for the
     * digits shows the largest they can.
     * 
     * @param commands The commands of the frame.
     * @param value The number, zero or more, in units of its last digit.
     * @param digits The count of the digits.
     * @param decimals The count of those after the point, zero for none.
     * @param x The left of the digits, in pixels.
     * @param y The top of the digits, in pixels.
     * @param size The height of the digits, in pixels.
     * @param color The color of the lit segments.
     */
    void renderNumber(CommandBuffer commands,
                      int value,
                      int digits,
                      int decimals,
                      double x,
                      double y,
                      double size,
                      int color)
    {
        int left = Math.min(value, getMaximum(digits));
        final int first = digits - Math.max(decimals + 1, countFigures(left));
        for (int i = first; i < digits; i++)
        {
            final double center = x + (i * PITCH + (DIGIT + LEAN) / 2.0) * size;
            renderGlow(commands, center, y + size / 2.0, 2.0 * size, 2.0 * size, color);
        }
        shapes.layer(layer).blend(BlendMode.NORMAL);
        for (int i = digits - 1; i >= 0; i--)
        {
            final double digitX = x + i * PITCH * size;
            renderDigit(commands, i >= first ? FIGURES[left % TEN] : 0, digitX, y, size, color);
            if (decimals > 0 && i == digits - 1 - decimals)
            {
                final double side = SEGMENT * size;
                fill(commands, color, digitX + (DIGIT + PITCH - SEGMENT) / 2.0 * size, y + size - side, side, side);
            }
            left /= TEN;
        }
    }

    /**
     * Add a bar of segments, from the left or from the bottom.
     * 
     * @param commands The commands of the frame.
     * @param x The left, in pixels.
     * @param y The top, in pixels.
     * @param width The width, in pixels: the bar goes up when it is under the height.
     * @param height The height, in pixels.
     * @param count The count of the segments.
     * @param lit The count of those that are lit.
     * @param alerts The count of the last ones, which alert.
     * @param color The color of the other ones.
     */
    void renderBar(CommandBuffer commands,
                   double x,
                   double y,
                   double width,
                   double height,
                   int count,
                   int lit,
                   int alerts,
                   int color)
    {
        final boolean up = height > width;
        final double step = (up ? height : width) / (count - GAP);
        final double size = step * (1.0 - GAP);
        for (int i = 0; i < count; i++)
        {
            final int on = i < count - alerts ? color : ALERT;
            if (up)
            {
                renderLight(commands, x, y + height - size - i * step, width, size, on, i < lit);
            }
            else
            {
                renderLight(commands, x + i * step, y, size, height, on, i < lit);
            }
        }
    }

    /**
     * Add a light, a rectangle, with its glow when it is lit.
     * 
     * @param commands The commands of the frame.
     * @param x The left, in pixels.
     * @param y The top, in pixels.
     * @param width The width, in pixels.
     * @param height The height, in pixels.
     * @param color The color when it is lit.
     * @param lit <code>true</code> if it is lit.
     */
    void renderLight(CommandBuffer commands,
                     double x,
                     double y,
                     double width,
                     double height,
                     int color,
                     boolean lit)
    {
        if (lit)
        {
            final double around = 2.0 * Math.min(width, height);
            renderGlow(commands, x + width / 2.0, y + height / 2.0, width + around, height + around, color);
        }
        fill(commands, lit ? color : getUnlit(color), x, y, width, height);
    }

    /**
     * Add the glow of something lit.
     * 
     * @param commands The commands of the frame.
     * @param x Its center, horizontally, in pixels.
     * @param y Its center, vertically, in pixels.
     * @param width The width of the glow, in pixels.
     * @param height The height of the glow, in pixels.
     * @param color The color.
     */
    void renderGlow(CommandBuffer commands, double x, double y, double width, double height, int color)
    {
        commands.add(textures.getGlow(), 0, 0, BoardTextures.GLOW_SIZE, BoardTextures.GLOW_SIZE)
                .pivot(GLOW_CENTER, GLOW_CENTER)
                .position((float) x, (float) y)
                .scale((float) (width / BoardTextures.GLOW_SIZE), (float) (height / BoardTextures.GLOW_SIZE))
                .tint(color)
                .alpha((float) GLOW_ALPHA)
                .blend(BlendMode.ADDITIVE)
                .layer(layer);
    }

    /**
     * Add a filled rectangle.
     * 
     * @param commands The commands of the frame.
     * @param color Its color.
     * @param x Its left, in pixels.
     * @param y Its top, in pixels.
     * @param width Its width, in pixels.
     * @param height Its height, in pixels.
     */
    void fill(CommandBuffer commands, int color, double x, double y, double width, double height)
    {
        shapes.layer(layer)
              .blend(BlendMode.NORMAL)
              .color(color)
              .fillRectangle(commands, (float) x, (float) y, (float) width, (float) height);
    }

    /**
     * Add a digit, its lit segments and its unlit ones.
     * 
     * @param commands The commands of the frame.
     * @param segments The lit segments, one bit each.
     * @param x The left, in pixels.
     * @param y The top, in pixels.
     * @param size The height, in pixels.
     * @param color The color of the lit segments.
     */
    private void renderDigit(CommandBuffer commands, int segments, double x, double y, double size, int color)
    {
        for (int i = 0; i < ENDS.length; i++)
        {
            shapes.color((segments >> i & 1) == 0 ? getUnlit(color) : color).width((float) (SEGMENT * size));
            renderSegment(commands, i, x, y, size, END);
            shapes.width((float) (SEGMENT * size * TIP));
            renderSegment(commands, i, x, y, size, END * TIP);
        }
    }

    /**
     * Add a segment of a digit, in the color, the width and the mixing of the shapes.
     * 
     * @param commands The commands of the frame.
     * @param segment The segment.
     * @param x The left of the digit, in pixels.
     * @param y The top of the digit, in pixels.
     * @param size The height of the digit, in pixels.
     * @param end What the segment leaves free at its ends, as a share of its width.
     */
    private void renderSegment(CommandBuffer commands, int segment, double x, double y, double size, double end)
    {
        final int[] ends = ENDS[segment];
        final double free = end * SEGMENT;
        final boolean flat = ends[1] == ends[2 + 1];
        final double wide = DIGIT - SEGMENT;
        final double high = 1.0 - SEGMENT;
        final double left = SEGMENT / 2.0 + ends[0] / 2.0 * wide + (flat ? free : 0.0);
        final double right = SEGMENT / 2.0 + ends[2] / 2.0 * wide - (flat ? free : 0.0);
        final double top = SEGMENT / 2.0 + ends[1] / 2.0 * high + (flat ? 0.0 : free);
        final double bottom = SEGMENT / 2.0 + ends[2 + 1] / 2.0 * high - (flat ? 0.0 : free);
        shapes.line(commands,
                    (float) (x + (left + LEAN * (1.0 - top)) * size),
                    (float) (y + top * size),
                    (float) (x + (right + LEAN * (1.0 - bottom)) * size),
                    (float) (y + bottom * size));
    }

    /**
     * Add a filled rectangle with rounded corners, in the color of the shapes.
     * 
     * @param commands The commands of the frame.
     * @param x The left, in pixels.
     * @param y The top, in pixels.
     * @param width The width, in pixels.
     * @param height The height, in pixels.
     * @param radius The radius of the corners, in pixels.
     */
    private void fillRounded(CommandBuffer commands, double x, double y, double width, double height, double radius)
    {
        for (int i = 0; i < CORNER.length; i += 2)
        {
            final double across = CORNER[i] * radius;
            final double along = CORNER[i + 1] * radius;
            shapes.fillRectangle(commands,
                                 (float) (x + across),
                                 (float) (y + along),
                                 (float) (width - 2.0 * across),
                                 (float) (height - 2.0 * along));
        }
    }
}
