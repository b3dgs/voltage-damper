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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.voltagedamper.Game;
import com.b3dgs.voltagedamper.board.BoardLoader;
import com.b3dgs.voltagedamper.roster.Boost;
import com.b3dgs.voltagedamper.roster.Buildable;
import com.b3dgs.voltagedamper.roster.Catalog;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.strings.Strings;
import com.b3dgs.voltagedamper.world.Refusal;

/**
 * Test {@link Display}, and that the displays are seen on every board.
 */
final class DisplayTest
{
    /** The color of the lit segments. */
    private static final int LIT = 0xFFFF9A1E;
    /** Height of the digits. */
    private static final double SIZE = 100.0;
    /** Precision of a place. */
    private static final double PRECISION = 1.0E-6;
    /** Lowest contrast of what is lit against its window, the one of a small text at its best. */
    private static final double ON_WINDOW = 7.0;
    /** Lowest contrast of what is lit against the board, the one of a large text and of a sign. */
    private static final double ON_BOARD = 3.0;
    /** Smallest turn between the hues of a board and of its displays, in degrees: they are opposite colors. */
    private static final double OPPOSITE = 120.0;
    /** Smallest turn between the hues of a display and of an alert, in degrees. */
    private static final double ALERT = 25.0;
    /** Widest tip, in reference pixels: the width of a frame of 4 to 3, without the space kept at its edges. */
    private static final double TIP = 944.0;
    /** What a button leaves to the mode of the Smelters inside its border, in reference pixels. */
    private static final double MODE = 70.0;

    /** The game resources. */
    private final Resources resources = Game.createResources();
    /** The store. */
    private final CountingStore store = new CountingStore();

    /**
     * Get the light of a color, as the contrast of the accessibility rules of the web counts it.
     * 
     * @param color The color.
     * @return The light, from 0 to 1.
     */
    private static double getLight(int color)
    {
        final double[] weights = {0.0722, 0.7152, 0.2126};
        double light = 0.0;
        for (int i = 0; i < weights.length; i++)
        {
            final double value = (color >> 8 * i & 0xFF) / 255.0;
            light += weights[i] * (value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4));
        }
        return light;
    }

    /**
     * Get the contrast of two colors.
     * 
     * @param light The lighter one.
     * @param dark The darker one.
     * @return The contrast, 1 for the same light.
     */
    private static double getContrast(int light, int dark)
    {
        return (getLight(light) + 0.05) / (getLight(dark) + 0.05);
    }

    /**
     * Get the turn between the hues of two colors.
     * 
     * @param first The first color.
     * @param second The second color.
     * @return The turn, from 0 to 180 degrees.
     */
    private static double getTurn(int first, int second)
    {
        final double turn = Math.abs(getHue(first) - getHue(second)) % 360.0;
        return Math.min(turn, 360.0 - turn);
    }

    /**
     * Get the hue of a color.
     * 
     * @param color The color.
     * @return The hue, in degrees.
     */
    private static double getHue(int color)
    {
        final double red = color >> 16 & 0xFF;
        final double green = color >> 8 & 0xFF;
        final double blue = color & 0xFF;
        return Math.toDegrees(Math.atan2(Math.sqrt(3.0) * (green - blue), 2.0 * red - green - blue));
    }

    /**
     * Count the commands of a number that have the color of the lit segments, its glow left aside, each one
     * being opaque before its own opacity.
     * 
     * @param value The number.
     * @param digits The count of its digits.
     * @param decimals The count of those after the point.
     * @return The count.
     */
    private int countLit(int value, int digits, int decimals)
    {
        final CommandBuffer commands = new CommandBuffer(1280, 720, 1024);
        try (BoardTextures textures = new BoardTextures(resources, store, BoardLoader.load(resources, "radio"), "green"))
        {
            new Display(textures, textures.getShapes(), Hud.LAYER)
                .renderNumber(commands, value, digits, decimals, 0.0, 0.0, SIZE, LIT);
            final RenderCommand command = new RenderCommand();
            int count = 0;
            for (int i = 0; i < commands.size(); i++)
            {
                commands.read(i, command);
                assertEquals(0xFF, command.getTint() >>> 24);
                if (command.getTint() == LIT && command.getTexture() != textures.getGlow())
                {
                    count++;
                }
            }
            return count;
        }
    }

    /**
     * Create the test.
     */
    DisplayTest()
    {
        super();
    }

    /**
     * Test the segments that are lit, two lines each and the point one: no zero in front, but the one before the
     * point, and the largest number the digits can show instead of a wrong one.
     * 
     * @param value The number.
     * @param digits The count of its digits.
     * @param decimals The count of those after the point.
     * @param segments The lit segments.
     * @param points The lit points.
     */
    @ParameterizedTest
    @CsvSource({"0, 5, 0, 6, 0", "1, 1, 0, 2, 0", "300, 5, 0, 17, 0", "28, 3, 1, 12, 1", "4, 3, 1, 10, 1",
                "99999, 5, 0, 30, 0", "100000, 5, 0, 30, 0", "1000, 3, 1, 18, 1"})
    void testSegments(int value, int digits, int decimals, int segments, int points)
    {
        assertEquals(2 * segments + points, countLit(value, digits, decimals));
    }

    /**
     * Test the sizes of a number.
     */
    @Test
    void testSizes()
    {
        assertEquals(65.0, Display.getWidth(1, SIZE), PRECISION);
        assertEquals(149.0, Display.getWidth(2, SIZE), PRECISION);
        assertEquals(9, Display.getMaximum(1));
        assertEquals(99_999, Display.getMaximum(5));
    }

    /**
     * Test the lit segments of a bar: the last one from nine tenths, where the load is near the supply.
     * 
     * @param share The value.
     * @param lit The lit segments of ten.
     */
    @ParameterizedTest
    @CsvSource({"-1.0, 0", "0.0, 0", "0.01, 1", "0.55, 6", "0.89, 9", "0.9, 10", "1.0, 10", "3.0, 10"})
    void testBar(double share, int lit)
    {
        assertEquals(lit, Display.getLit(share, 10));
    }

    /**
     * Test that the overload and its digit fit the button of the reset in every language, at the sizes they are drawn.
     */
    @Test
    void testOverloadFits()
    {
        final StrokeFont font = StrokeFont.load(resources);
        final double window = new ResetButton().getWidth() - 2.0 * Display.BORDER;
        for (final String language : Strings.LANGUAGES)
        {
            final String word = Strings.load(resources, language).get(Strings.OVERLOAD);

            assertTrue(font.getWidth(word, 16.0) + 14.0 + Display.getWidth(1, 20.0) <= window, language);
        }
    }

    /**
     * Test that the displays of each theme are seen: a color opposite to the one of the board, bright on its window,
     * and apart from the one of the alerts.
     */
    @Test
    void testContrast()
    {
        final List<Theme> themes = Themes.load(resources);
        for (final Theme theme : themes)
        {
            final int lit = theme.display();

            assertTrue(getContrast(lit, Display.WINDOW) >= ON_WINDOW, theme.name());
            assertTrue(getContrast(lit, theme.mask()) >= ON_BOARD, theme.name());
            assertTrue(getTurn(lit, theme.mask()) >= OPPOSITE, theme.name());
            assertTrue(getTurn(lit, Display.ALERT) >= ALERT, theme.name());
        }
        assertEquals(themes.size(), themes.stream().map(Theme::display).distinct().count());
    }

    /**
     * Test that the widest line of each tip fits a frame as wide as it is high by 4 to 3, and each mode of the Smelters
     * its button, in every language.
     */
    @Test
    void testTipsFit()
    {
        try (BoardTextures textures = new BoardTextures(resources, store, BoardLoader.load(resources, "radio"), "green"))
        {
            final TipPainter painter = new TipPainter(textures, 0);
            for (final String language : Strings.LANGUAGES)
            {
                final StringTable strings = Strings.load(resources, language);
                for (final String mode : List.of(Strings.AUTOMATIC, Strings.MANUAL))
                {
                    final double width = textures.getFont().getWidth(strings.get(mode), ButtonPainter.MODE);

                    assertTrue(width <= MODE, language + strings.get(mode) + width);
                }
                for (final HudButton button : HudButton.values())
                {
                    final TipText text = TipText.of(strings, button);

                    assertTrue(painter.getWidth(text, "START", strings.get(Strings.DARK)) <= TIP, language + text);
                    assertTrue(painter.getWidth(text, null, strings.get(Strings.UNARMED)) <= TIP, language + text);
                }
                for (final Buildable kind : Catalog.getAll())
                {
                    final TipText text = TipText.of(strings, kind);
                    for (final Refusal refusal : Refusal.values())
                    {
                        final String reason = strings.get(Strings.getRefusalKey(refusal.getText()));

                        assertTrue(painter.getWidth(text, null, reason) <= TIP, language + text + reason);
                    }
                }
            }
        }
    }

    /**
     * Test the facts of a tip: the current given or drawn, with its tenths when it has some, and the time.
     */
    @Test
    void testTipFacts()
    {
        final StringTable strings = Strings.load(resources, Strings.REFERENCE);

        assertEquals("Gives 12 A   Takes 10 s", TipText.of(strings, ComponentKind.TRANSFORMER).facts());
        assertEquals("Draws 2.5 A   Takes 4 s", TipText.of(strings, ComponentKind.RESISTOR).facts());
        assertEquals("Takes 3 s", TipText.of(strings, ComponentKind.FUSE).facts());
        assertNull(TipText.of(strings, Boost.OVERCLOCK).facts());
    }
}
