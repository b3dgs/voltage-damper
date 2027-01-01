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

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.voltagedamper.world.Effects;
import com.b3dgs.voltagedamper.world.World;

/**
 * Draws the fights over the lights: the arcs, each a broken line that jumps at every moment in the color of its player,
 * and the bursts of what is lost.
 */
final class EffectPainter
{
    /** Color of the heart of an arc. */
    private static final int HEART = 0xFFFFFFFF;
    /** Color of the heat of a burst. */
    private static final int HEAT = 0xFFFFA040;
    /** Width of the heart of an arc, in pixels of the pictures. */
    private static final float LINE = 4.0F;
    /** Width of the halo of an arc, in pixels of the pictures. */
    private static final float HALO = 16.0F;
    /** Opacity of the halo of an arc. */
    private static final double HALO_ALPHA = 0.5;
    /** Number of pieces of an arc. */
    private static final int PIECES = 6;
    /** How far an arc goes aside, as a share of its length. */
    private static final double ASIDE = 0.12;
    /** The times an arc jumps each second. */
    private static final double JUMPS = 30.0;
    /** The numbers that tell two arcs from each other, and two pieces. */
    private static final long MIX = 8_191L;
    /** The bits kept to draw a number. */
    private static final int BITS = 1_023;
    /** Width of the glow where an arc strikes, in cells. */
    private static final double STRIKE = 1.3;
    /** How much a burst grows over its time. */
    private static final double GROWTH = 1.6;
    /** Center of the glow, in pixels. */
    private static final float GLOW_CENTER = (float) (BoardTextures.GLOW_SIZE / 2.0);

    /** What shows of the fights. */
    private final Effects effects;
    /** The textures. */
    private final BoardTextures textures;
    /** The shapes. */
    private final Shapes shapes;

    /**
     * Create the painter.
     * 
     * @param world The match.
     * @param textures The textures, with the shapes.
     */
    EffectPainter(World world, BoardTextures textures)
    {
        super();
        this.textures = textures;
        effects = world.getEffects();
        shapes = textures.getShapes();
    }

    /**
     * Add the effects to the commands, whose viewport is the one of the view.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param time The simulated time, in seconds.
     */
    void render(CommandBuffer commands, BoardView view, double time)
    {
        shapes.layer(BoardPainter.LAYER_GLOW).blend(BlendMode.ADDITIVE);
        for (int i = 0; i < Effects.CAPACITY; i++)
        {
            final double left = effects.getLeft(i);
            if (left > 0.0 && effects.isBurst(i))
            {
                final double size = effects.getSize(i) * (1.0 + (1.0 - left) * GROWTH);
                glow(commands, view, i, size, SideColors.get(effects.getSide(i)), left);
                glow(commands, view, i, size * left, HEAT, left);
            }
            else if (left > 0.0)
            {
                final int color = SideColors.get(effects.getSide(i));
                shapes.color(color).width(HALO);
                renderArc(commands, view, i, time, HALO_ALPHA * left);
                shapes.color(HEART).width(LINE);
                renderArc(commands, view, i, time, left);
                glow(commands, view, i, STRIKE, color, left);
            }
        }
    }

    /**
     * Add the line of an arc.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param effect The rank of the arc.
     * @param time The simulated time, in seconds.
     * @param alpha Its opacity.
     */
    private void renderArc(CommandBuffer commands, BoardView view, int effect, double time, double alpha)
    {
        final double dx = effects.getToX(effect) - effects.getFromX(effect);
        final double dy = effects.getToY(effect) - effects.getFromY(effect);
        final long seed = (long) (time * JUMPS) * MIX + effect;
        double x = effects.getFromX(effect);
        double y = effects.getFromY(effect);
        for (int i = 1; i <= PIECES; i++)
        {
            final double share = i / (double) PIECES;
            final double drawn = (RandomSource.mix64(seed * MIX + i) & BITS) / (double) BITS;
            final double aside = i == PIECES ? 0.0 : (drawn + drawn - 1.0) * ASIDE;
            final double nextX = effects.getFromX(effect) + dx * share - dy * aside;
            final double nextY = effects.getFromY(effect) + dy * share + dx * aside;
            shapes.line(commands, view.toViewX(x), view.toViewY(y), view.toViewX(nextX), view.toViewY(nextY));
            commands.alpha((float) alpha);
            x = nextX;
            y = nextY;
        }
    }

    /**
     * Add a glow at the end of an effect.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param effect The rank of the effect.
     * @param size Its width, in cells.
     * @param color Its color.
     * @param alpha Its opacity.
     */
    private void glow(CommandBuffer commands, BoardView view, int effect, double size, int color, double alpha)
    {
        final float scale = (float) (size * BoardView.ART / BoardTextures.GLOW_SIZE);
        commands.add(textures.getGlow(), 0, 0, BoardTextures.GLOW_SIZE, BoardTextures.GLOW_SIZE)
                .pivot(GLOW_CENTER, GLOW_CENTER)
                .position(view.toViewX(effects.getToX(effect)), view.toViewY(effects.getToY(effect)))
                .scale(scale, scale)
                .tint(color)
                .alpha((float) alpha)
                .blend(BlendMode.ADDITIVE)
                .layer(BoardPainter.LAYER_GLOW);
    }
}
