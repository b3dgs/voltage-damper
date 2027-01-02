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

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.render.RenderBackend;

/**
 * The shaders of the game on a renderer, registered once. What the renderer cannot run is left out, and the board is
 * drawn without it.
 */
public final class Shaders
{
    /** The renderer. */
    private final RenderBackend renderer;
    /** The gloss of a component. */
    private final Material partGloss = new Material(new Gloss(true));
    /** The gloss of the board, the whole frame: for a GPU only. */
    private final Material boardGloss = new Material(new Gloss(false));
    /** The component being soldered. */
    private final Material solder = new Material(new Solder());

    /** The surge of an overload. */
    private final Surge surge = new Surge();
    /** <code>true</code> if the effects over the whole screen show. */
    private boolean filtered = true;

    /**
     * Register the shaders, and compile them now rather than in the middle of the game.
     * 
     * @param renderer The renderer.
     * @return The shaders.
     */
    public static Shaders register(RenderBackend renderer)
    {
        if (!renderer.isSupported(Bloom.FILTER))
        {
            renderer.register(new Bloom());
        }
        renderer.prepare(Bloom.FILTER);
        final Shaders shaders = new Shaders(renderer);
        shaders.register(shaders.partGloss);
        shaders.register(shaders.boardGloss);
        shaders.register(shaders.solder);
        return shaders;
    }

    /**
     * Create the shaders.
     * 
     * @param renderer The renderer.
     */
    private Shaders(RenderBackend renderer)
    {
        super();
        this.renderer = renderer;
    }

    /**
     * Register the shader of a material, and compile it.
     * 
     * @param material The material.
     */
    private void register(Material material)
    {
        renderer.registerShader(material.getShader());
        renderer.prepareShader(material.getShader());
    }

    /**
     * Show the effects over the whole screen, or not: the bloom and the surge of an overload.
     * 
     * @param shown <code>true</code> to show them.
     */
    public void setFiltered(boolean shown)
    {
        filtered = shown;
    }

    /**
     * Advance the effects that last by one step.
     * 
     * @param tripped <code>true</code> if something is tripped by an overload.
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(boolean tripped, double stepSeconds)
    {
        surge.update(tripped, stepSeconds);
    }

    /**
     * Give the gloss of the lamp to the entry just added to the commands.
     * 
     * @param commands The commands of the frame.
     * @param relief The relief of the picture.
     * @param lampX The place of the lamp, horizontally, in pixels of the picture.
     * @param lampY The place of the lamp, vertically, in pixels of the picture, Y down.
     * @param lampHeight The height of the lamp, in pixels of the picture.
     * @param strength The strength of the gloss.
     */
    public void shine(CommandBuffer commands,
                      Relief relief,
                      double lampX,
                      double lampY,
                      double lampHeight,
                      double strength)
    {
        final Material gloss = relief.large() ? boardGloss : partGloss;
        gloss.setDetail(relief.texture());
        gloss.setValue(Gloss.RELIEF_X.name(), (float) relief.x());
        gloss.setValue(Gloss.RELIEF_Y.name(), (float) relief.y());
        gloss.setValue(Gloss.RELIEF_WIDTH.name(), (float) relief.width());
        gloss.setValue(Gloss.RELIEF_HEIGHT.name(), (float) relief.height());
        gloss.setValue(Gloss.LAMP_X.name(), (float) lampX);
        gloss.setValue(Gloss.LAMP_Y.name(), (float) lampY);
        gloss.setValue(Gloss.LAMP_HEIGHT.name(), (float) lampHeight);
        gloss.setValue(Gloss.STRENGTH.name(), (float) strength);
        commands.material(gloss);
    }

    /**
     * Draw the entry just added to the commands as a component being soldered.
     * 
     * @param commands The commands of the frame.
     * @param noise The texture of the noise that tells where the solder melts first.
     * @param progress The share of the work done, from 0 to 1.
     */
    public void solder(CommandBuffer commands, int noise, double progress)
    {
        solder.setDetail(noise);
        solder.setValue(Solder.PROGRESS.name(), (float) progress);
        commands.material(solder);
    }

    /**
     * Add the bloom, and the surge while it lasts, over what is drawn up to a layer, in the current viewport.
     * 
     * @param commands The commands of the frame.
     * @param layer The last layer it reads: those above stay sharp.
     */
    public void bloom(CommandBuffer commands, int layer)
    {
        if (filtered && renderer.isSupported(Bloom.FILTER))
        {
            renderer.setParameter(Bloom.FILTER, Bloom.SURGE.name(), (float) surge.getStrength());
            commands.effect(layer, Bloom.FILTER);
        }
    }
}
