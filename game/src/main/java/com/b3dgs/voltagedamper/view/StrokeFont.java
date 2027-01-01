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

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The letters of the silkscreen of the boards, drawn as lines at any height: sharp whatever the display and the zoom,
 * where the font of the engine grows by whole steps only. They are capitals: a small letter takes the one of its
 * capital, and a letter the font has not takes a question mark.
 */
public final class StrokeFont
{
    /** The file of the letters, written with the boards. */
    public static final ResourceKey FILE = new ResourceKey("fonts/silk.json");
    /** The format of the file. */
    public static final String FORMAT = "game.font";
    /** The version of the format. */
    public static final int VERSION = 1;
    /** Width of the lines, as a share of the height of a letter. */
    public static final double LINE = 0.14;
    /** Member of the file: its format. */
    private static final String KEY_FORMAT = "format";
    /** Member of the file: its letters. */
    private static final String KEY_GLYPHS = "glyphs";
    /** What a letter the font has not is drawn as. */
    private static final char MISSING = '?';
    /** The characters the font can have: the first ones, up to the accents of the languages of the game. */
    private static final int CHARACTERS = 0x180;
    /** Space between two letters, in units of their grid. */
    private static final int SPACE = 2;

    /** The lines of each letter, x then y of their points, Y down, <code>null</code> for a letter it has not. */
    private final int[][][] glyphs = new int[CHARACTERS][][];
    /** The width of a letter, in units of its grid. */
    private final int width;
    /** The height of a letter, in units of its grid. */
    private final int height;

    /**
     * Load the font.
     * 
     * @param resources The game resources.
     * @return The font.
     * @throws DefinitionException If the file is invalid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the file cannot be read.
     */
    public static StrokeFont load(Resources resources)
    {
        return new StrokeFont(resources.readJson(FILE, new JsonReader()).asObject());
    }

    /**
     * Create the font.
     * 
     * @param root Its file.
     * @throws DefinitionException If the file is invalid.
     */
    private StrokeFont(JsonObject root)
    {
        super();
        if (!FORMAT.equals(root.get(KEY_FORMAT).asString()) || root.get("version").asInt() != VERSION)
        {
            throw new DefinitionException("Not a " + FORMAT + " of version " + VERSION, root, FILE.path(), KEY_FORMAT);
        }
        width = root.get("width").asInt();
        height = root.get("height").asInt();
        final JsonObject values = root.get(KEY_GLYPHS).asObject();
        for (int i = 0; i < values.size(); i++)
        {
            glyphs[values.getKey(i).charAt(0)] = readGlyph(values.getValue(i).asArray());
        }
    }

    /**
     * Check if the font has a letter, or its capital.
     * 
     * @param letter The letter.
     * @return <code>true</code> if it has.
     */
    public boolean has(char letter)
    {
        final char capital = Character.toUpperCase(letter);
        return capital < CHARACTERS && glyphs[capital] != null;
    }

    /**
     * Get the width of a text.
     * 
     * @param text The text.
     * @param size The height of its letters.
     * @return The width, in the unit of the height.
     */
    public double getWidth(CharSequence text, double size)
    {
        return Math.max(0, text.length() * (width + SPACE) - SPACE) * size / height;
    }

    /**
     * Draw a text on one line, in the color, the layer and the mixing of the shapes, whose width changes.
     * 
     * @param commands The commands of the frame.
     * @param shapes The shapes.
     * @param text The text.
     * @param x The left of the text, in pixels.
     * @param y The top of its letters, in pixels.
     * @param size The height of its letters, in pixels.
     */
    public void draw(CommandBuffer commands, Shapes shapes, CharSequence text, double x, double y, double size)
    {
        final double unit = size / height;
        shapes.width((float) (size * LINE));
        for (int i = 0; i < text.length(); i++)
        {
            final double left = x + i * (width + SPACE) * unit;
            final int[][] lines = glyphs[has(text.charAt(i)) ? Character.toUpperCase(text.charAt(i)) : MISSING];
            for (final int[] line : lines)
            {
                draw(commands, shapes, line, left, y, unit);
            }
        }
    }

    /**
     * Read a letter.
     * 
     * @param values Its lines in the file.
     * @return Its lines.
     * @throws DefinitionException If a line has fewer than two points.
     */
    private static int[][] readGlyph(JsonArray values)
    {
        final int[][] lines = new int[values.size()][];
        for (int i = 0; i < lines.length; i++)
        {
            final JsonArray points = values.get(i).asArray();
            if (points.size() < 2 + 2 || points.size() % 2 != 0)
            {
                throw new DefinitionException("A line has two points at least, x then y of each one",
                                              points,
                                              FILE.path(),
                                              KEY_GLYPHS);
            }
            lines[i] = new int[points.size()];
            for (int j = 0; j < lines[i].length; j++)
            {
                lines[i][j] = points.get(j).asInt();
            }
        }
        return lines;
    }

    /**
     * Draw a line of a letter, or a dot when its ends are the same.
     * 
     * @param commands The commands of the frame.
     * @param shapes The shapes.
     * @param line Its points.
     * @param x The left of the letter, in pixels.
     * @param y The top of the letter, in pixels.
     * @param unit The unit of its grid, in pixels.
     */
    private static void draw(CommandBuffer commands, Shapes shapes, int[] line, double x, double y, double unit)
    {
        for (int i = 2; i < line.length; i += 2)
        {
            final float x1 = (float) (x + line[i - 2] * unit);
            final float y1 = (float) (y + line[i - 1] * unit);
            if (line[i] == line[i - 2] && line[i + 1] == line[i - 1])
            {
                final float side = shapes.getWidth();
                final double half = side / 2.0;
                shapes.fillRectangle(commands, (float) (x1 - half), (float) (y1 - half), side, side);
            }
            else
            {
                shapes.line(commands, x1, y1, (float) (x + line[i] * unit), (float) (y + line[i + 1] * unit));
            }
        }
    }
}
