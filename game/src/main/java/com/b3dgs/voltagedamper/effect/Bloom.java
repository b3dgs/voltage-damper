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

import com.b3dgs.lionengine.render.CpuFilter;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FilterPass;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.PassScale;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The bloom of the board: what is bright spreads its light around, the corners are darker, and the picture tears while
 * a surge lasts. Four passes on the GPU, {@link CpuBloom} without one.
 */
final class Bloom implements CustomFilter
{
    /** The filter. */
    static final OutputFilter FILTER = new OutputFilter("voltagedamper:bloom", FilterKind.POST);
    /** From where a channel is bright, from 0 to 1. */
    static final FilterParameter THRESHOLD = new FilterParameter("threshold", 0.62F, 0.0F, 1.0F);
    /** The strength of the glow. */
    static final FilterParameter GLOW = new FilterParameter("glow", 1.1F, 0.0F, 4.0F);
    /** How much darker the corners are: half of it in the corner itself. */
    static final FilterParameter CORNERS = new FilterParameter("corners", 0.3F, 0.0F, 2.0F);
    /** The strength of the surge. */
    static final FilterParameter SURGE = new FilterParameter("surge", 0.0F, 0.0F, 1.0F);

    /** The size of the first pass, as a share of the frame. */
    private static final float QUARTER = 0.25F;
    /** The size of the passes that spread the light, as a share of the frame. */
    private static final float EIGHTH = 0.125F;

    /**
     * Create the filter.
     */
    Bloom()
    {
        super();
    }

    /**
     * Create a pass that reads the one before smoothly.
     * 
     * @param name The name of its shader.
     * @param scale The size of its picture.
     * @return The pass.
     */
    private static FilterPass pass(String name, PassScale scale)
    {
        return new FilterPass(FilterPass.Format.ENGINE,
                              new ResourceKey("shaders/bloom-" + name + ".frag"),
                              null,
                              scale,
                              true,
                              0,
                              null);
    }

    @Override
    public OutputFilter getFilter()
    {
        return FILTER;
    }

    @Override
    public List<FilterParameter> getParameters()
    {
        return List.of(THRESHOLD, GLOW, CORNERS, SURGE);
    }

    @Override
    public List<FilterPass> getPasses()
    {
        return List.of(pass("bright", PassScale.output(QUARTER)),
                       pass("across", PassScale.output(EIGHTH)),
                       pass("down", PassScale.output(EIGHTH)),
                       pass("compose", PassScale.OUTPUT_SIZE));
    }

    @Override
    public CpuFilter getCpuFilter()
    {
        return new CpuBloom();
    }
}
