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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Reads the themes of the game from the file {@code themes/themes.json} of its resources, of the format
 * {@value #FORMAT}. The script that draws the boards reads the same file.
 */
public final class Themes
{
    /** The format of the file. */
    public static final String FORMAT = "game.themes";
    /** The version of the format. */
    public static final int VERSION = 1;
    /** The file of the themes. */
    public static final ResourceKey FILE = new ResourceKey("themes/themes.json");
    /** Member of the file: its format. */
    private static final String KEY_FORMAT = "format";
    /** Member of the file: its themes. */
    private static final String KEY_THEMES = "themes";
    /** Start of the message of a wrong color. */
    private static final String NOT_A_COLOR = "Not a color: ";
    /** Length of a color, written {@code #rrggbb}. */
    private static final int COLOR_LENGTH = 7;
    /** Base of the digits of a color. */
    private static final int HEXADECIMAL = 16;

    /**
     * Load the themes.
     * 
     * @param resources The game resources.
     * @return The themes, in the order of the file, the default one first.
     * @throws DefinitionException If the file is invalid or has no theme.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the file cannot be read.
     */
    public static List<Theme> load(Resources resources)
    {
        final JsonObject root = resources.readJson(FILE, new JsonReader()).asObject();
        if (!FORMAT.equals(root.get(KEY_FORMAT).asString()) || root.get("version").asInt() != VERSION)
        {
            throw new DefinitionException("Not a " + FORMAT + " of version " + VERSION, root, FILE.path(), KEY_FORMAT);
        }
        final JsonArray values = root.get(KEY_THEMES).asArray();
        if (values.size() == 0)
        {
            throw new DefinitionException("No theme", values, FILE.path(), KEY_THEMES);
        }
        final List<Theme> themes = new ArrayList<>();
        for (int i = 0; i < values.size(); i++)
        {
            final JsonObject value = values.get(i).asObject();
            themes.add(new Theme(value.get("name").asString(),
                                 color(value, "mask"),
                                 color(value, "bench"),
                                 color(value, "ambient"),
                                 color(value, "lamp"),
                                 color(value, "power"),
                                 color(value, "signal"),
                                 color(value, "accent"),
                                 color(value, "display")));
        }
        return List.copyOf(themes);
    }

    /**
     * Read a color of a theme.
     * 
     * @param theme The theme in the file.
     * @param member The member of the color.
     * @return The color, as {@code 0xRRGGBB}.
     * @throws DefinitionException If the color is not written {@code #rrggbb}.
     */
    private static int color(JsonObject theme, String member)
    {
        final String text = theme.get(member).asString();
        if (text.length() == COLOR_LENGTH && text.charAt(0) == '#')
        {
            try
            {
                return Integer.parseInt(text.substring(1), HEXADECIMAL);
            }
            catch (final NumberFormatException exception)
            {
                throw new DefinitionException(NOT_A_COLOR + exception.getMessage(), theme, FILE.path(), member);
            }
        }
        throw new DefinitionException(NOT_A_COLOR + text, theme, FILE.path(), member);
    }

    /**
     * Private constructor.
     */
    private Themes()
    {
        throw new UnsupportedOperationException();
    }
}
