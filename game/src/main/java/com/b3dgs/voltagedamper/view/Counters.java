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
import com.b3dgs.voltagedamper.strings.Strings;
import com.b3dgs.voltagedamper.world.World;

/**
 * The two counters of the player, at the top of the frame: its copper, and the current its grid draws against the one
 * it gives, with a bar that fills and changes of color as the load comes near the supply.
 */
final class Counters
{
    /** Color of the copper. */
    static final int COPPER = 0xFFFFB070;
    /** Color of what is missing, or over the limit. */
    static final int MISSING = 0xFFFF4030;
    /** Color of a current far from the supply. */
    private static final int CALM = 0xFF60F0FF;
    /** Color of a current near the supply. */
    private static final int WARNING = 0xFFFFB030;
    /** Share of the supply from which the load is near it. */
    private static final double NEAR = 0.9;
    /** Color of a panel. */
    private static final int PANEL = 0xD0101418;
    /** Color of a panel whose copper is missing for an order. */
    private static final int ALERT = 0xF0701810;
    /** Color of the bar behind the load. */
    private static final int BACK = 0xFF2A3038;
    /** Color of the tile of the copper. */
    private static final int TILE = 0xFFB87333;
    /** Color of the letters on the tile. */
    private static final int ON_TILE = 0xFF2A1408;
    /** Distance from the top of the frame, in reference pixels. */
    private static final double TOP = 12.0;
    /** Height of a panel, in reference pixels. */
    private static final double HEIGHT = 36.0;
    /** Width of the panel of the copper, in reference pixels. */
    private static final double COPPER_WIDTH = 128.0;
    /** Width of the panel of the current, in reference pixels. */
    private static final double CURRENT_WIDTH = 214.0;
    /** Space between the panels, in reference pixels. */
    private static final double SPACE = 10.0;
    /** Space between a panel and what it holds, in reference pixels. */
    private static final double PADDING = 7.0;
    /** Side of a sign, in reference pixels. */
    private static final double SIGN = 22.0;
    /** Height of the letters, in reference pixels. */
    private static final double LETTERS = 16.0;
    /** Height of the letters on the tile, in reference pixels. */
    private static final double SMALL = 10.0;
    /** Top of the letters of the current in its panel, in reference pixels. */
    private static final double CURRENT_TOP = 6.0;
    /** Top of the bar in its panel, in reference pixels. */
    private static final double BAR_TOP = 27.0;
    /** Height of the bar, in reference pixels. */
    private static final double BAR = 4.0;
    /** Width of the lines, in reference pixels. */
    private static final double LINE = 1.5;
    /** Milliamperes in the last digit shown. */
    private static final int DIGIT = 100;
    /** Milliamperes in an ampere. */
    private static final int AMPERE = 1_000;
    /** Base of the digits. */
    private static final int TEN = 10;
    /** The sign of the copper. */
    private static final String SYMBOL = "Cu";
    /** The sign of the current, a flash of lightning: x then y of its points, as shares of its side. */
    private static final double[] FLASH = {0.62, 0.0, 0.16, 0.56, 0.48, 0.56, 0.36, 1.0, 0.86, 0.4, 0.54, 0.4};

    /** The match. */
    private final World world;
    /** The shapes. */
    private final Shapes shapes;
    /** The font. */
    private final StrokeFont font;
    /** The texts. */
    private final StringTable strings;
    /** The copper, written. */
    private final StringBuilder copperText = new StringBuilder();
    /** The current, written. */
    private final StringBuilder currentText = new StringBuilder();
    /** The copper that is written. */
    private int written = -1;
    /** The load that is written, in tenths of ampere. */
    private int load = -1;
    /** The supply that is written, in milliamperes. */
    private int supply = -1;

    /**
     * Create the counters.
     * 
     * @param world The match.
     * @param textures The textures, with the shapes and the font.
     * @param strings The texts.
     */
    Counters(World world, BoardTextures textures, StringTable strings)
    {
        super();
        this.world = world;
        this.strings = strings;
        shapes = textures.getShapes();
        font = textures.getFont();
    }

    /**
     * Add the counters to the commands, which have no viewport.
     * 
     * @param commands The commands of the frame.
     * @param view The view, for the size of the frame.
     * @param marks What the player points at, for the copper missing for an order.
     * @param accent The color of the borders.
     */
    void render(CommandBuffer commands, BoardView view, Marks marks, int accent)
    {
        write();
        final double unit = Math.max(1, view.getFrameHeight()) / (double) BoardView.REFERENCE_HEIGHT;
        final double left = (view.getFrameWidth() - (COPPER_WIDTH + SPACE + CURRENT_WIDTH) * unit) / 2.0;
        final double top = TOP * unit;
        shapes.layer(Hud.LAYER).blend(BlendMode.NORMAL);

        final boolean missing = marks.getShortage() > 0.0;
        panel(commands, left, COPPER_WIDTH, unit, missing ? ALERT : PANEL, accent);
        final double sign = SIGN * unit;
        final double signX = left + PADDING * unit;
        final double signY = top + PADDING * unit;
        rectangle(commands, TILE, signX, signY, sign, sign);
        shapes.color(ON_TILE);
        font.draw(commands,
                  shapes,
                  SYMBOL,
                  signX + (sign - font.getWidth(SYMBOL, SMALL * unit)) / 2.0,
                  signY + (SIGN - SMALL) / 2.0 * unit,
                  SMALL * unit);
        shapes.color(missing ? MISSING : COPPER);
        final double textTop = top + (HEIGHT - LETTERS) / 2.0 * unit;
        font.draw(commands, shapes, copperText, signX + sign + PADDING * unit, textTop, LETTERS * unit);

        final double second = left + (COPPER_WIDTH + SPACE) * unit;
        panel(commands, second, CURRENT_WIDTH, unit, PANEL, accent);
        final double share = getShare();
        final int color = getColor(share);
        final double flashX = second + PADDING * unit;
        shapes.color(color).width((float) (LINE * unit));
        for (int i = 0; i < FLASH.length; i += 2)
        {
            final int next = (i + 2) % FLASH.length;
            shapes.line(commands,
                        (float) (flashX + FLASH[i] * sign),
                        (float) (signY + FLASH[i + 1] * sign),
                        (float) (flashX + FLASH[next] * sign),
                        (float) (signY + FLASH[next + 1] * sign));
        }
        final double textX = flashX + sign + PADDING * unit;
        font.draw(commands, shapes, currentText, textX, top + CURRENT_TOP * unit, LETTERS * unit);
        final double barWidth = (CURRENT_WIDTH - SIGN - PADDING - PADDING - PADDING) * unit;
        rectangle(commands, BACK, textX, top + BAR_TOP * unit, barWidth, BAR * unit);
        rectangle(commands, color, textX, top + BAR_TOP * unit, barWidth * Math.min(1.0, share), BAR * unit);
    }

    /**
     * Get the color of a load.
     * 
     * @param share Its share of the supply.
     * @return The color.
     */
    private static int getColor(double share)
    {
        final int color;
        if (share > 1.0)
        {
            color = MISSING;
        }
        else
        {
            color = share >= NEAR ? WARNING : CALM;
        }
        return color;
    }

    /**
     * Get the load of the grid.
     * 
     * @return Its share of the supply, over 1 for a load over it.
     */
    private double getShare()
    {
        final double share;
        if (world.getSupply() > 0)
        {
            share = world.getLoad() / (double) world.getSupply();
        }
        else
        {
            share = world.getLoad() > 0 ? 2.0 : 0.0;
        }
        return share;
    }

    /**
     * Write the values that changed.
     */
    private void write()
    {
        if (written != world.getCopper())
        {
            written = world.getCopper();
            copperText.setLength(0);
            copperText.append(written);
        }
        final int tenths = (world.getLoad() + DIGIT - 1) / DIGIT;
        if (load != tenths || supply != world.getSupply())
        {
            load = tenths;
            supply = world.getSupply();
            currentText.setLength(0);
            strings.append(currentText,
                           Strings.CURRENT,
                           Integer.toString(load / TEN),
                           Integer.toString(load % TEN),
                           Integer.toString(supply / AMPERE));
        }
    }

    /**
     * Add a panel at the top of the frame.
     * 
     * @param commands The commands of the frame.
     * @param x Its left, in pixels.
     * @param width Its width, in reference pixels.
     * @param unit Pixels of the frame per reference pixel.
     * @param color Its color.
     * @param accent The color of its border.
     */
    private void panel(CommandBuffer commands, double x, double width, double unit, int color, int accent)
    {
        rectangle(commands, color, x, TOP * unit, width * unit, HEIGHT * unit);
        shapes.color(accent)
              .width((float) (LINE * unit))
              .rectangle(commands, (float) x, (float) (TOP * unit), (float) (width * unit), (float) (HEIGHT * unit));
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
    private void rectangle(CommandBuffer commands, int color, double x, double y, double width, double height)
    {
        shapes.color(color).fillRectangle(commands, (float) x, (float) y, (float) width, (float) height);
    }
}
