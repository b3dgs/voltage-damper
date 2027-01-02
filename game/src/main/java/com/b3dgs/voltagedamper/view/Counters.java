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
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.strings.Strings;
import com.b3dgs.voltagedamper.world.Breaker;
import com.b3dgs.voltagedamper.world.Colony;
import com.b3dgs.voltagedamper.world.World;

/**
 * The display of the player, at the top of the frame, in one case: its copper, and the current its grid draws against
 * the one it gives, with a bar of segments that fills as the load comes near the supply, where the grid is the nearest
 * to an overload.
 */
final class Counters
{
    /** Color behind the copper while some is missing for an order. */
    private static final int MISSING = 0xFF4A100C;
    /** Distance from the top of the frame, in reference pixels. */
    private static final double TOP = 8.0;
    /** Height of the case, in reference pixels. */
    private static final double HEIGHT = 56.0;
    /** Height of the digits, in reference pixels. */
    private static final double DIGITS = 21.0;
    /** Top of the digits in the case, in reference pixels. */
    private static final double DIGITS_TOP = 25.0;
    /** Height of the printed letters, in reference pixels. */
    private static final double LETTERS = 9.0;
    /** Top of the printed letters in the case, in reference pixels. */
    private static final double LETTERS_TOP = 10.0;
    /** Height of the signs printed next to the digits, in reference pixels. */
    private static final double SIGN = 12.0;
    /** Space around what a window holds, in reference pixels. */
    private static final double PADDING = 10.0;
    /** Space between the numbers and their signs, in reference pixels. */
    private static final double SPACE = 6.0;
    /** Width of the bar, in reference pixels. */
    private static final double BAR = 90.0;
    /** Segments of the bar, a tenth of the supply each. */
    private static final int SEGMENTS = 10;
    /** Digits of the copper. */
    private static final int COPPER_DIGITS = 5;
    /** Digits of the load, the last one for its tenths. */
    private static final int LOAD_DIGITS = 3;
    /** Digits of the supply. */
    private static final int SUPPLY_DIGITS = 2;
    /** Milliamperes in the last digit of the load. */
    private static final int TENTH = 100;
    /** Milliamperes in an ampere. */
    private static final int AMPERE = 1_000;
    /** What stands between the load and the supply. */
    private static final String OF = "/";
    /** What follows the copper extracted per second. */
    private static final String PER_SECOND = "/s";
    /** The widest copper extracted per second. */
    private static final String MOST_INCOME = "+888" + PER_SECOND;
    /** The sign of the amperes. */
    private static final String UNIT = "A";

    /** What the player has. */
    private final Colony player;
    /** The painter of the display. */
    private final Display display;
    /** The shapes. */
    private final Shapes shapes;
    /** The font. */
    private final StrokeFont font;
    /** The color of the lit segments. */
    private final int lit;
    /** The name of the copper. */
    private final String copperName;
    /** The name of the current. */
    private final String currentName;
    /** The copper extracted per second that is written. */
    private int income;
    /** What is written of it. */
    private String incomeText = "";
    /** The width of the copper, in reference pixels. */
    private final double copperWidth;
    /** The place of the supply from the left of the current, in reference pixels. */
    private final double supplyLeft;
    /** The place of the bar from the left of the current, in reference pixels. */
    private final double barLeft;

    /**
     * Create the counters.
     * 
     * @param world The match.
     * @param textures The textures, with the shapes and the font.
     * @param strings The texts.
     * @param lit The color of the lit segments.
     */
    Counters(World world, BoardTextures textures, StringTable strings, int lit)
    {
        super();
        player = world.getColony(Side.PLAYER);
        this.lit = lit;
        display = new Display(textures, textures.getShapes(), Hud.LAYER);
        shapes = textures.getShapes();
        font = textures.getFont();
        copperName = strings.get(Strings.COPPER);
        currentName = strings.get(Strings.CURRENT);
        copperWidth = Math.max(Display.getWidth(COPPER_DIGITS, DIGITS),
                               font.getWidth(copperName, LETTERS) + SPACE + font.getWidth(MOST_INCOME, LETTERS));
        supplyLeft = Display.getWidth(LOAD_DIGITS, DIGITS) + SPACE + font.getWidth(OF, SIGN) + SPACE;
        barLeft = supplyLeft + Display.getWidth(SUPPLY_DIGITS, DIGITS) + SPACE + font.getWidth(UNIT, SIGN) + PADDING;
    }

    /**
     * Add the counters to the commands, which have no viewport.
     * 
     * @param commands The commands of the frame.
     * @param view The view, for the size of the frame.
     * @param marks What the player points at, for the copper missing for an order.
     */
    void render(CommandBuffer commands, BoardView view, Marks marks)
    {
        final double unit = Math.max(1, view.getFrameHeight()) / (double) BoardView.REFERENCE_HEIGHT;
        final double around = Display.BORDER + PADDING;
        final double width = (around + copperWidth + 2.0 * PADDING + barLeft + BAR + around) * unit;
        final double left = (view.getFrameWidth() - width) / 2.0;
        display.renderCase(commands, left, TOP * unit, width, HEIGHT * unit, unit);

        final boolean missing = marks.getShortage() > 0.0;
        if (missing)
        {
            display.fill(commands,
                         MISSING,
                         left + Display.BORDER * unit,
                         (TOP + Display.BORDER) * unit,
                         (copperWidth + 2.0 * PADDING) * unit,
                         (HEIGHT - 2.0 * Display.BORDER) * unit);
        }
        final double copperX = left + around * unit;
        final double digits = (TOP + DIGITS_TOP) * unit;
        final double size = DIGITS * unit;
        print(commands, copperName, copperX, TOP + LETTERS_TOP, LETTERS, unit);
        renderIncome(commands, copperX, unit);
        display.renderNumber(commands,
                             player.getCopper(),
                             COPPER_DIGITS,
                             0,
                             copperX,
                             digits,
                             size,
                             missing ? Display.ALERT : lit);

        final double currentX = copperX + (copperWidth + 2.0 * PADDING) * unit;
        final double signs = TOP + DIGITS_TOP + DIGITS - SIGN;
        final double share = player.getStress();
        final int color = share >= Breaker.WARNING ? Display.ALERT : lit;
        print(commands, currentName, currentX, TOP + LETTERS_TOP, LETTERS, unit);
        display.renderNumber(commands,
                             (player.getLoad() + TENTH - 1) / TENTH,
                             LOAD_DIGITS,
                             1,
                             currentX,
                             digits,
                             size,
                             color);
        final double ofX = currentX + (Display.getWidth(LOAD_DIGITS, DIGITS) + SPACE) * unit;
        print(commands, OF, ofX, signs, SIGN, unit);
        final double supplyX = currentX + supplyLeft * unit;
        display.renderNumber(commands, player.getSupply() / AMPERE, SUPPLY_DIGITS, 0, supplyX, digits, size, lit);
        final double unitX = supplyX + (Display.getWidth(SUPPLY_DIGITS, DIGITS) + SPACE) * unit;
        print(commands, UNIT, unitX, signs, SIGN, unit);
        display.renderBar(commands,
                          currentX + barLeft * unit,
                          digits,
                          BAR * unit,
                          size,
                          SEGMENTS,
                          Display.getLit(share, SEGMENTS),
                          1,
                          lit);
    }

    /**
     * Add the copper extracted per second, if there is some, next to the name of the copper.
     * 
     * @param commands The commands of the frame.
     * @param copperX The left of the copper, in pixels.
     * @param unit Pixels of the frame per reference pixel.
     */
    private void renderIncome(CommandBuffer commands, double copperX, double unit)
    {
        final int current = player.getIncome();
        if (current != income)
        {
            income = current;
            incomeText = "+" + current + PER_SECOND;
        }
        if (current > 0)
        {
            final double left = copperX + (copperWidth - font.getWidth(incomeText, LETTERS)) * unit;
            shapes.color(lit);
            font.draw(commands, shapes, incomeText, left, (TOP + LETTERS_TOP) * unit, LETTERS * unit);
        }
    }

    /**
     * Add a printed text.
     * 
     * @param commands The commands of the frame.
     * @param text The text.
     * @param x Its left, in pixels.
     * @param y Its top, in reference pixels.
     * @param size The height of its letters, in reference pixels.
     * @param unit Pixels of the frame per reference pixel.
     */
    private void print(CommandBuffer commands, String text, double x, double y, double size, double unit)
    {
        shapes.color(Display.PRINTED);
        font.draw(commands, shapes, text, x, y * unit, size * unit);
    }
}
