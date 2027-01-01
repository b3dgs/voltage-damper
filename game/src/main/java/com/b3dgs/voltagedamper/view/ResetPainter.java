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
 * Draws the button that resets what an overload tripped, while something is: the seconds left in the dark and a bar
 * that fills with them, then the reset, which beats until it is pressed.
 */
final class ResetPainter
{
    /** Color of the button while it waits. */
    private static final int PANEL = 0xF0301010;
    /** Color of the button that can be pressed. */
    private static final int READY = 0xFFFFB030;
    /** Color of the letters on the button that can be pressed. */
    private static final int ON_READY = 0xFF2A1408;
    /** Color of the beat of the button. */
    private static final int BEAT = 0xFFFFFFFF;
    /** Strongest opacity of the beat. */
    private static final double BEAT_ALPHA = 0.35;
    /** Turn of the beat, in degrees per second. */
    private static final double BEAT_TURN = 360.0;
    /** Height of the letters, in reference pixels. */
    private static final double LETTERS = 18.0;
    /** Height of the bar, in reference pixels. */
    private static final double BAR = 5.0;
    /** Width of the lines, in reference pixels. */
    private static final double LINE = 2.0;

    /** The breaker. */
    private final Breaker breaker;
    /** The shapes. */
    private final Shapes shapes;
    /** The font. */
    private final StrokeFont font;
    /** The texts. */
    private final StringTable strings;
    /** The button. */
    private final ResetButton button;
    /** The text of the button that can be pressed. */
    private final String reset;
    /** The text of the button that waits. */
    private final StringBuilder text = new StringBuilder();
    /** The seconds that are written. */
    private int seconds = -1;

    /**
     * Create the painter.
     * 
     * @param world The match.
     * @param textures The textures, with the shapes and the font.
     * @param strings The texts.
     * @param button The button.
     */
    ResetPainter(World world, BoardTextures textures, StringTable strings, ResetButton button)
    {
        super();
        this.strings = strings;
        this.button = button;
        breaker = world.getColony(Side.PLAYER).getBreaker();
        shapes = textures.getShapes();
        font = textures.getFont();
        reset = strings.get(Strings.RESET);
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
            final boolean ready = breaker.isReady();
            shapes.layer(Hud.LAYER).blend(BlendMode.NORMAL).color(ready ? READY : PANEL);
            fill(commands, button.getWidth(), button.getHeight(), button.getY());
            if (ready)
            {
                shapes.color(BEAT);
                fill(commands, button.getWidth(), button.getHeight(), button.getY());
                commands.alpha((float) (BEAT_ALPHA * (1.0 + Angles.sin(time * BEAT_TURN)) / 2.0));
            }
            else
            {
                final double bar = BAR * button.getUnit();
                shapes.color(Counters.MISSING);
                fill(commands,
                     button.getWidth() * (1.0 - breaker.getDark() / Breaker.DARK_TIME),
                     bar,
                     button.getY() + button.getHeight() - bar);
                write();
            }
            shapes.color(ready ? READY : Counters.MISSING)
                  .width((float) (LINE * button.getUnit()))
                  .rectangle(commands,
                             (float) button.getX(),
                             (float) button.getY(),
                             (float) button.getWidth(),
                             (float) button.getHeight());
            final CharSequence shown = ready ? reset : text;
            final double size = LETTERS * button.getUnit();
            shapes.color(ready ? ON_READY : Counters.MISSING);
            font.draw(commands,
                      shapes,
                      shown,
                      button.getX() + (button.getWidth() - font.getWidth(shown, size)) / 2.0,
                      button.getY() + (button.getHeight() - size) / 2.0,
                      size);
        }
    }

    /**
     * Write the seconds left when they changed.
     */
    private void write()
    {
        final int left = (int) Math.ceil(breaker.getDark());
        if (seconds != left)
        {
            seconds = left;
            text.setLength(0);
            strings.append(text, Strings.OVERLOAD, Integer.toString(left));
        }
    }

    /**
     * Add a filled rectangle from the left of the button.
     * 
     * @param commands The commands of the frame.
     * @param width Its width, in pixels.
     * @param height Its height, in pixels.
     * @param top Its top, in pixels.
     */
    private void fill(CommandBuffer commands, double width, double height, double top)
    {
        shapes.fillRectangle(commands, (float) button.getX(), (float) top, (float) width, (float) height);
    }
}
