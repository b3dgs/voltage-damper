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
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.world.Breaker;
import com.b3dgs.voltagedamper.world.Colony;

/**
 * Draws the state of the components of the grid as lights: the relay diodes that give their field, the fuses that
 * split the grid, which beat near an overload, what tripped, and what waits for its start. What a component lost of its
 * life shows as a gauge under it, and a line in the color of the opponent runs around the components of the opponent.
 */
final class LampPainter
{
    /** Color of a fuse near an overload, and of what starts or waits for it. */
    private static final int WARNING = 0xFFFFB030;
    /** Color of what tripped. */
    private static final int TRIPPED = 0xFFFF3020;
    /** Color behind a gauge. */
    private static final int BACK = 0xC0101418;
    /** Color of an overclocked component. */
    private static final int FAST = 0xFF90C8FF;
    /** Color of the charge of a capacitor. */
    private static final int CHARGE = 0xFF60D0FF;
    /** Color of the life left. */
    static final int LIFE = 0xFF70E070;
    /** Beat of a light, in degrees per second. */
    private static final double BEAT = 540.0;
    /** Weakest light of a beat. */
    private static final double LOW = 0.45;
    /** Width of a light, in cells. */
    private static final double LAMP = 1.6;
    /** Width of the light of a component that starts, in cells. */
    private static final double PEAK = 3.2;
    /** Width of the line around a component of the opponent, in pixels of the pictures. */
    private static final float LINE = 4.0F;
    /** Height of a gauge, in cells. */
    private static final double GAUGE = 0.12;
    /** Distance from a footprint down to its gauge, in cells. */
    private static final double GAUGE_DOWN = 0.14;
    /** Center of the glow, in pixels. */
    private static final float GLOW_CENTER = (float) (BoardTextures.GLOW_SIZE / 2.0);

    /** What the player has. */
    private final Colony colony;
    /** The grid of power. */
    private final PowerGrid grid;
    /** The breaker. */
    private final Breaker breaker;
    /** The color of the player. */
    private final int color;
    /** The textures. */
    private final BoardTextures textures;
    /** The shapes. */
    private final Shapes shapes;

    /**
     * Create the painter.
     * 
     * @param colony What the player has.
     * @param textures The textures, with the shapes.
     */
    LampPainter(Colony colony, BoardTextures textures)
    {
        super();
        this.colony = colony;
        this.textures = textures;
        grid = colony.getGrid();
        breaker = colony.getBreaker();
        color = SideColors.get(colony.getSide());
        shapes = textures.getShapes();
    }

    /**
     * Add the lights and the gauges to the commands, whose viewport is the one of the view.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param time The simulated time, in seconds.
     */
    void render(CommandBuffer commands, BoardView view, double time)
    {
        final double beat = LOW + (1.0 - LOW) * (1.0 + Angles.sin(time * BEAT)) / 2.0;
        final boolean near = colony.getStress() >= Breaker.WARNING;
        for (int i = 0; i < grid.size(); i++)
        {
            final ComponentKind kind = grid.getKind(i);
            if (grid.isFuse(i) && (kind != null || colony.getSide() == Side.PLAYER))
            {
                renderFuse(commands, view, i, near, beat);
            }
            else if (kind != null)
            {
                renderComponent(commands, view, i, kind, beat);
            }
            if (kind != null)
            {
                renderState(commands, view, i, kind);
            }
        }
    }

    /**
     * Add whose a component is, its life once it is hurt and its charge if it holds one.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param footprint The rank of its footprint.
     * @param kind What it is.
     */
    private void renderState(CommandBuffer commands, BoardView view, int footprint, ComponentKind kind)
    {
        final Footprint place = grid.getFootprint(footprint);
        renderOwner(commands, view, place);
        if (breaker.getLife(footprint) < 1.0)
        {
            renderGauge(commands, view, place, -GAUGE_DOWN, breaker.getLife(footprint), LIFE);
        }
        if (kind.getStorage() != null)
        {
            final double level = colony.getReserves().getLevel(footprint);
            renderGauge(commands, view, place, place.height() - GAUGE_DOWN, level, CHARGE);
        }
    }

    /**
     * Add the light of a fuse, if it splits the grid or is blown.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param footprint Its footprint.
     * @param near <code>true</code> near an overload.
     * @param beat The strength of a light that beats.
     */
    private void renderFuse(CommandBuffer commands, BoardView view, int footprint, boolean near, double beat)
    {
        if (grid.isBlown(footprint))
        {
            glow(commands, view, footprint, TRIPPED, LAMP, 1.0);
        }
        else if (grid.isPowered(footprint) && grid.isSplitting(footprint))
        {
            glow(commands, view, footprint, near ? WARNING : color, LAMP, near ? beat : 1.0);
        }
    }

    /**
     * Add the light of a component of the player.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param footprint Its footprint.
     * @param kind The component.
     * @param beat The strength of a light that beats.
     */
    private void renderComponent(CommandBuffer commands, BoardView view, int footprint, ComponentKind kind, double beat)
    {
        if (grid.isTripped(footprint))
        {
            glow(commands, view, footprint, TRIPPED, LAMP, beat);
        }
        else if (grid.isWaiting(footprint))
        {
            glow(commands, view, footprint, WARNING, LAMP, beat);
        }
        else if (grid.isPowered(footprint) && breaker.isStarting(footprint))
        {
            glow(commands, view, footprint, WARNING, PEAK, 1.0);
        }
        else if (colony.getOverclock().isRunning(footprint))
        {
            glow(commands, view, footprint, FAST, PEAK, beat);
        }
        else if (grid.isPowered(footprint) && kind == ComponentKind.RELAY)
        {
            glow(commands, view, footprint, color, LAMP, grid.getVoltage(footprint));
        }
    }

    /**
     * Add the line around a component that tells whose it is.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param footprint Its footprint.
     */
    private void renderOwner(CommandBuffer commands, BoardView view, Footprint footprint)
    {
        shapes.layer(BoardPainter.LAYER_MARKS)
              .blend(BlendMode.NORMAL)
              .width(LINE)
              .color(color)
              .rectangle(commands,
                         view.toViewX(footprint.x()),
                         view.toViewY((double) footprint.y() + footprint.height()),
                         (float) (footprint.width() * (double) BoardView.ART),
                         (float) (footprint.height() * (double) BoardView.ART));
    }

    /**
     * Add a gauge as wide as a component.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param footprint Its footprint.
     * @param up Distance from the bottom of the footprint up to the top of the gauge, in cells.
     * @param share The share of the gauge that is full.
     * @param full The color of this share.
     */
    private void renderGauge(CommandBuffer commands,
                             BoardView view,
                             Footprint footprint,
                             double up,
                             double share,
                             int full)
    {
        final float x = view.toViewX(footprint.x());
        final float y = view.toViewY(footprint.y() + up);
        final double width = (double) footprint.width() * BoardView.ART;
        final float height = (float) (GAUGE * BoardView.ART);
        shapes.layer(BoardPainter.LAYER_MARKS).blend(BlendMode.NORMAL);
        shapes.color(BACK).fillRectangle(commands, x, y, (float) width, height);
        shapes.color(full).fillRectangle(commands, x, y, (float) (width * share), height);
    }

    /**
     * Add a light on a component.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param footprint Its footprint.
     * @param color The color of the light.
     * @param size Its width, in cells.
     * @param strength Its strength, from 0 to 1.
     */
    private void glow(CommandBuffer commands, BoardView view, int footprint, int color, double size, double strength)
    {
        final float scale = (float) (size * BoardView.ART / BoardTextures.GLOW_SIZE);
        commands.add(textures.getGlow(), 0, 0, BoardTextures.GLOW_SIZE, BoardTextures.GLOW_SIZE)
                .pivot(GLOW_CENTER, GLOW_CENTER)
                .position(view.toViewX(grid.getX(footprint)), view.toViewY(grid.getY(footprint)))
                .scale(scale, scale)
                .tint(color)
                .alpha((float) strength)
                .blend(BlendMode.ADDITIVE)
                .layer(BoardPainter.LAYER_GLOW);
    }
}
