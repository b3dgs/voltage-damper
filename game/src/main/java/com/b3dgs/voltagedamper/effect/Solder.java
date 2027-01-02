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
 * A component being soldered, with a noise as its detail: a pale ghost where the work is not done yet, and solder that
 * glows where it has just melted. The fragment shader {@code shaders/solder.frag} computes the same.
 */
final class Solder implements CustomShader
{
    /** The share of the work done. */
    static final FilterParameter PROGRESS = new FilterParameter("progress", 0.0F, 0.0F, 1.0F);

    /** The file of the fragment shader. */
    private static final ResourceKey FILE = new ResourceKey("shaders/solder.frag");
    /** Side of the noise, in pixels. */
    private static final double SIDE = 64.0;
    /** How far from done the solder glows. */
    private static final double MELT = 0.15;
    /** Opacity of the ghost. */
    private static final double GHOST = 0.35;
    /** Red of the ghost of a white pixel. */
    private static final double GHOST_RED = 0.25;
    /** Green of the ghost of a white pixel. */
    private static final double GHOST_GREEN = 0.55;
    /** Blue of the ghost of a white pixel. */
    private static final double GHOST_BLUE = 0.65;
    /** Green of the solder when it has just melted. */
    private static final double HOT_GREEN = 0.9;
    /** Blue of the solder when it has just melted. */
    private static final double HOT_BLUE = 0.6;
    /** What the solder about to melt loses of its green. */
    private static final double COLD_GREEN = 0.45;
    /** What the solder about to melt loses of its blue. */
    private static final double COLD_BLUE = 0.5;
    /** What a black pixel keeps of the color of the ghost. */
    private static final double DARK = 0.4;
    /** Largest value of a channel. */
    private static final int CHANNEL = 0xFF;
    /** Shift of the opacity. */
    private static final int ALPHA = 24;
    /** Shift of the red. */
    private static final int RED = 16;
    /** Shift of the green. */
    private static final int GREEN = 8;
    /** Mask of the opacity. */
    private static final int OPACITY = 0xFF000000;

    /**
     * Create the shader.
     */
    Solder()
    {
        super();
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
        final int noise = input.getDetail((float) (input.getX() / SIDE), (float) (input.getY() / SIDE));
        final double left = (double) (noise >> RED & CHANNEL) / CHANNEL - input.getValue(0) * (1.0 + MELT);
        final int result;
        if (left <= 0.0)
        {
            result = color;
        }
        else if (left < MELT)
        {
            final double cold = left / MELT;
            result = color & OPACITY | pack(1.0, HOT_GREEN - COLD_GREEN * cold, HOT_BLUE - COLD_BLUE * cold);
        }
        else
        {
            final int most = Math.max(color >> RED & CHANNEL, Math.max(color >> GREEN & CHANNEL, color & CHANNEL));
            final double light = DARK + (1.0 - DARK) * most / CHANNEL;
            result = (int) ((color >>> ALPHA) * GHOST) << ALPHA
                     | pack(GHOST_RED * light, GHOST_GREEN * light, GHOST_BLUE * light);
        }
        return result;
    }

    /**
     * Make a color without its opacity.
     * 
     * @param red The red, from 0 to 1.
     * @param green The green, from 0 to 1.
     * @param blue The blue, from 0 to 1.
     * @return The color, as {@code 0xRRGGBB}.
     */
    private static int pack(double red, double green, double blue)
    {
        return (int) (red * CHANNEL) << RED | (int) (green * CHANNEL) << GREEN | (int) (blue * CHANNEL);
    }

    @Override
    public ResourceKey getFragmentShader()
    {
        return FILE;
    }

    @Override
    public CpuShader getCpuShader()
    {
        return Solder::shade;
    }

    @Override
    public List<FilterParameter> getParameters()
    {
        return List.of(PROGRESS);
    }
}
