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
import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.strings.Strings;
import com.b3dgs.voltagedamper.world.Breaker;
import com.b3dgs.voltagedamper.world.World;

/**
 * Draws the button that resets what an overload tripped, while something is: a display with the seconds left in the
 * dark and a bar of segments that fills with them, then a lit key, which beats until it is pressed.
 */
final class ResetPainter
{
    /** Color of the letters on the key. */
    private static final int ON_READY = 0xFF140A04;
    /** Color of the beat of the key. */
    private static final int BEAT = 0xFFFFFFFF;
    /** Strongest opacity of the beat. */
    private static final double BEAT_ALPHA = 0.35;
    /** Turn of the beat, in degrees per second. */
    private static final double BEAT_TURN = 360.0;
    /** Height of the letters, in reference pixels. */
    private static final double LETTERS = 16.0;
    /** Top of what is written while the button waits, in reference pixels. */
    private static final double TEXT_TOP = 10.0;
    /** Height of the digit, in reference pixels. */
    private static final double DIGITS = 20.0;
    /** Space between the word and the digit, in reference pixels. */
    private static final double SPACE = 14.0;
    /** Space around the bar, in reference pixels. */
    private static final double PADDING = 9.0;
    /** Top of the bar, in reference pixels. */
    private static final double BAR_TOP = 34.0;
    /** Height of the bar, in reference pixels. */
    private static final double BAR = 4.0;

    /** The breaker. */
    private final Breaker breaker;
    /** The painter of the display. */
    private final Display display;
    /** The shapes. */
    private final Shapes shapes;
    /** The font. */
    private final StrokeFont font;
    /** The button. */
    private final ResetButton button;
    /** The color of the key. */
    private final int lit;
    /** The text of the button that can be pressed. */
    private final String reset;
    /** The text of the button that waits. */
    private final String overload;

    /**
     * Create the painter.
     * 
     * @param world The match.
     * @param textures The textures, with the shapes and the font.
     * @param strings The texts.
     * @param button The button.
     * @param lit The color of the key.
     */
    ResetPainter(World world, BoardTextures textures, StringTable strings, ResetButton button, int lit)
    {
        super();
        this.button = button;
        this.lit = lit;
        breaker = world.getColony(Side.PLAYER).getBreaker();
        display = new Display(textures, textures.getShapes(), Hud.LAYER);
        shapes = textures.getShapes();
        font = textures.getFont();
        reset = strings.get(Strings.RESET);
        overload = strings.get(Strings.OVERLOAD);
    }

    /**
     * Add the button to the commands, which have no viewport, if something is tripped.
     * 
     * @param commands The commands of the frame.
     * @param time The simulated time, in seconds.
     */
    void render(CommandBuffer commands, double time)
    {
        if (breaker.isTripped())
        {
            display.renderCase(commands,
                               button.getX(),
                               button.getY(),
                               button.getWidth(),
                               button.getHeight(),
                               button.getUnit());
            if (breaker.isReady())
            {
                renderKey(commands, time);
            }
            else
            {
                renderWait(commands);
            }
        }
    }

    /**
     * Add the key that can be pressed.
     * 
     * @param commands The commands of the frame.
     * @param time The simulated time, in seconds.
     */
    private void renderKey(CommandBuffer commands, double time)
    {
        final double border = Display.BORDER * button.getUnit();
        final double x = button.getX() + border;
        final double y = button.getY() + border;
        final double width = button.getWidth() - 2.0 * border;
        final double height = button.getHeight() - 2.0 * border;
        final double centerX = x + width / 2.0;
        final double centerY = y + height / 2.0;
        display.fill(commands, lit, x, y, width, height);
        display.fill(commands, BEAT, x, y, width, height);
        commands.alpha((float) (BEAT_ALPHA * (1.0 + Angles.sin(time * BEAT_TURN)) / 2.0));
        display.renderGlow(commands, centerX, centerY, width + width / 2.0, height * 2.0, lit);
        final double size = LETTERS * button.getUnit();
        shapes.blend(BlendMode.NORMAL).color(ON_READY);
        font.draw(commands, shapes, reset, centerX - font.getWidth(reset, size) / 2.0, centerY - size / 2.0, size);
    }

    /**
     * Add the display of the seconds left.
     * 
     * @param commands The commands of the frame.
     */
    private void renderWait(CommandBuffer commands)
    {
        final double unit = button.getUnit();
        final double size = LETTERS * unit;
        final double digits = DIGITS * unit;
        final double word = font.getWidth(overload, size);
        final double left = button.getX()
                            + (button.getWidth() - word - SPACE * unit - Display.getWidth(1, digits)) / 2.0;
        final double top = button.getY() + TEXT_TOP * unit;
        shapes.color(Display.ALERT);
        font.draw(commands, shapes, overload, left, top + (digits - size) / 2.0, size);
        display.renderGlow(commands, left + word / 2.0, top + digits / 2.0, word + digits, digits * 2.0, Display.ALERT);
        display.renderNumber(commands,
                             (int) Math.ceil(breaker.getDark()),
                             1,
                             0,
                             left + word + SPACE * unit,
                             top,
                             digits,
                             Display.ALERT);
        final int seconds = (int) Breaker.DARK_TIME;
        final double around = (Display.BORDER + PADDING) * unit;
        display.renderBar(commands,
                          button.getX() + around,
                          button.getY() + BAR_TOP * unit,
                          button.getWidth() - 2.0 * around,
                          BAR * unit,
                          seconds,
                          Display.getLit(1.0 - breaker.getDark() / Breaker.DARK_TIME, seconds),
                          seconds,
                          Display.ALERT);
    }
}
