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
package com.b3dgs.voltagedamper.effect;

import java.util.List;

import com.b3dgs.lionengine.render.CpuShader;
import com.b3dgs.lionengine.render.CustomShader;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.ShaderInput;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The gloss of the lamp on a picture with a relief, its detail: what turns halfway between the lamp and the eye shines,
 * metal more than plastic. The fragment shader {@code shaders/gloss.frag} computes the same.
 */
final class Gloss implements CustomShader
{
    /** The place of the lamp, horizontally, in pixels of the picture. */
    static final FilterParameter LAMP_X = new FilterParameter("lampX", 0.0F, -100_000.0F, 100_000.0F);
    /** The place of the lamp, vertically, in pixels of the picture, Y down. */
    static final FilterParameter LAMP_Y = new FilterParameter("lampY", 0.0F, -100_000.0F, 100_000.0F);
    /** The height of the lamp over the picture, in its pixels. */
    static final FilterParameter LAMP_HEIGHT = new FilterParameter("lampHeight", 100.0F, 1.0F, 100_000.0F);
    /** The strength of the gloss. */
    static final FilterParameter STRENGTH = new FilterParameter("strength", 0.0F, 0.0F, 2.0F);
    /** The left of the picture in its relief, in pixels. */
    static final FilterParameter RELIEF_X = new FilterParameter("reliefX", 0.0F, 0.0F, 16_384.0F);
    /** The top of the picture in its relief, in pixels. */
    static final FilterParameter RELIEF_Y = new FilterParameter("reliefY", 0.0F, 0.0F, 16_384.0F);
    /** The width of the relief, in pixels. */
    static final FilterParameter RELIEF_WIDTH = new FilterParameter("reliefWidth", 1.0F, 1.0F, 16_384.0F);
    /** The height of the relief, in pixels. */
    static final FilterParameter RELIEF_HEIGHT = new FilterParameter("reliefHeight", 1.0F, 1.0F, 16_384.0F);

    /** The file of the fragment shader. */
    private static final ResourceKey FILE = new ResourceKey("shaders/gloss.frag");
    /** Rank of the strength in the parameters. */
    private static final int STRENGTH_RANK = 3;
    /** Rank of the place of the picture in its relief, then of the size of the relief, in the parameters. */
    private static final int RELIEF_RANK = 4;
    /** Largest value of a channel. */
    private static final int CHANNEL = 0xFF;
    /** Half of the largest value of a channel. */
    private static final double HALF = CHANNEL / 2.0;
    /** Shift of the red. */
    private static final int RED = 16;
    /** Shift of the green. */
    private static final int GREEN = 8;
    /** Mask of the opacity. */
    private static final int OPACITY = 0xFF000000;
    /** How many times the shine is squared: the smaller it is, the wider the gloss. */
    private static final int SQUARES = 5;
    /** What any matter shines, metal or not. */
    private static final double MATTER = 0.1;
    /** Weakest shine worth adding. */
    private static final double LEAST = 0.01;

    /** <code>true</code> to have the version in Java. */
    private final boolean cpu;

    /**
     * Create the shader.
     * 
     * @param cpu <code>true</code> to have the version in Java, <code>false</code> for a picture too large for it,
     *            which a renderer without GPU then draws without gloss.
     */
    Gloss(boolean cpu)
    {
        super();
        this.cpu = cpu;
    }

    /**
     * Compute a pixel.
     * 
     * @param input The pixel.
     * @return Its color, as {@code 0xAARRGGBB}.
     */
    private static int shade(ShaderInput input)
    {
        final int color = input.getColor();
        if ((color & OPACITY) == 0)
        {
            return color;
        }
        final double x = input.getX();
        final double y = input.getY();
        final double u = (x + input.getValue(RELIEF_RANK)) / input.getValue(RELIEF_RANK + 2);
        final double v = (y + input.getValue(RELIEF_RANK + 1)) / input.getValue(RELIEF_RANK + 2 + 1);
        final int relief = input.getDetail((float) u, (float) v);
        final double reliefX = (relief >> RED & CHANNEL) / HALF - 1.0;
        final double reliefY = (relief >> GREEN & CHANNEL) / HALF - 1.0;
        final double reliefZ = (relief & CHANNEL) / HALF - 1.0;
        final double height = input.getValue(2);
        final double rayX = (input.getValue(0) - x) / height;
        final double rayY = (y - input.getValue(1)) / height;
        // The ray to the lamp, its length first, then halfway to the eye: both vectors are made of length 1 at the end.
        final double rayZ = 1.0 + Math.sqrt(rayX * rayX + rayY * rayY + 1.0);
        final double lengths = (reliefX * reliefX + reliefY * reliefY + reliefZ * reliefZ)
                               * (rayX * rayX + rayY * rayY + rayZ * rayZ);
        final double facing = Math.max(0.0, reliefX * rayX + reliefY * rayY + reliefZ * rayZ);
        double shine = facing * facing / lengths;
        for (int i = 1; i < SQUARES; i++)
        {
            shine *= shine;
        }
        shine *= input.getValue(STRENGTH_RANK);
        return shine < LEAST ? color : add(color, shine);
    }

    /**
     * Add the gloss to a color.
     * 
     * @param color The color.
     * @param shine The strength of the gloss there.
     * @return The color.
     */
    private static int add(int color, double shine)
    {
        final int red = color >> RED & CHANNEL;
        final int green = color >> GREEN & CHANNEL;
        final int blue = color & CHANNEL;
        final double metal = (double) Math.max(red, Math.max(green, blue)) / CHANNEL;
        final int low = add(green, metal, shine) << GREEN | add(blue, metal, shine);
        return color & OPACITY | add(red, metal, shine) << RED | low;
    }

    /**
     * Add the gloss to a channel.
     * 
     * @param value The channel.
     * @param metal How much the matter is metal, from 0 to 1.
     * @param shine The strength of the gloss there.
     * @return The channel.
     */
    private static int add(int value, double metal, double shine)
    {
        return Math.min(CHANNEL, (int) (value + (MATTER * CHANNEL + value * metal) * shine + 1.0 / 2.0));
    }

    @Override
    public ResourceKey getFragmentShader()
    {
        return FILE;
    }

    @Override
    public CpuShader getCpuShader()
    {
        return cpu ? Gloss::shade : null;
    }

    @Override
    public List<FilterParameter> getParameters()
    {
        return List.of(LAMP_X, LAMP_Y, LAMP_HEIGHT, STRENGTH, RELIEF_X, RELIEF_Y, RELIEF_WIDTH, RELIEF_HEIGHT);
    }
}
