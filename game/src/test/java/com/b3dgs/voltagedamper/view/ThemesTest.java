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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.voltagedamper.Game;

/**
 * Test {@link Theme} and {@link Themes}.
 */
final class ThemesTest
{
    /** The start of a file of themes. */
    private static final String START = "{\"format\":\"game.themes\",\"version\":1,\"themes\":[";
    /** The end of a file of themes. */
    private static final String END = "]}";
    /** The start of a theme, up to the color of its mask. */
    private static final String THEME = "{\"name\":\"one\",\"mask\":\"";
    /** The end of a theme, from the color of its mask. */
    private static final String COLORS = "\",\"bench\":\"#000002\",\"ambient\":\"#000003\",\"lamp\":\"#000004\","
                                         + "\"power\":\"#000005\",\"signal\":\"#000006\",\"accent\":\"#0000ff\",\"display\":\"#000007\"}";

    /**
     * Load themes written in memory.
     * 
     * @param content The content of the file.
     * @return The themes.
     * @throws IOException If the file cannot be written.
     */
    private static List<Theme> load(String content) throws IOException
    {
        final MemoryProvider provider = new MemoryProvider();
        try (OutputStream output = provider.openWrite(Themes.FILE))
        {
            output.write(content.getBytes(StandardCharsets.UTF_8));
        }
        return Themes.load(new Resources(provider));
    }

    /**
     * Create the test.
     */
    ThemesTest()
    {
        super();
    }

    /**
     * Test the themes of the game: the green one first, as the board of the first scene check, and each one with a
     * name and a color of mask of its own.
     */
    @Test
    void testGameThemes()
    {
        final List<Theme> themes = Themes.load(Game.createResources());

        assertEquals(List.of("green", "blue", "red"), themes.stream().map(Theme::name).toList());
        assertEquals(0x0D5238, themes.get(0).mask());
        assertEquals(themes.size(), themes.stream().map(Theme::mask).distinct().count());
        for (final Theme theme : themes)
        {
            assertNotEquals(theme.power(), theme.signal(), theme.name());
        }
    }

    /**
     * Test that the colors of a theme are read, and made opaque.
     * 
     * @throws IOException If the file cannot be written.
     */
    @Test
    void testColors() throws IOException
    {
        final Theme theme = load(START + THEME + "#0a0B0c" + COLORS + END).get(0);

        assertEquals(new Theme("one", 0x0A0B0C, 2, 3, 4, 5, 6, 0xFF, 7), theme);
        assertEquals(0xFF0A0B0C, Theme.opaque(theme.mask()));
    }

    /**
     * Test that a file of another format, without a theme or with a wrong color is refused.
     */
    @Test
    void testInvalid()
    {
        final String theme = THEME + "#000001" + COLORS;

        final String format = START.replace("game.themes", "game.board") + theme + END;
        final String version = START.replace(":1,", ":2,") + theme + END;

        assertThrows(DefinitionException.class, () -> load(format));
        assertThrows(DefinitionException.class, () -> load(version));
        assertThrows(DefinitionException.class, () -> load(START + END));
        assertThrows(DefinitionException.class, () -> load(START + THEME + "000001" + COLORS + END));
        assertThrows(DefinitionException.class, () -> load(START + THEME + "0000001" + COLORS + END));
        assertThrows(DefinitionException.class, () -> load(START + THEME + "#00000g" + COLORS + END));
        assertThrows(DefinitionException.class, () -> load(START + THEME + "#0001" + COLORS + END));
    }
}
