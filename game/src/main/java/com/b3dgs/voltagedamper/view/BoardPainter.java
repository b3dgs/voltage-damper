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

import java.util.List;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.Placement;
import com.b3dgs.voltagedamper.board.Pulses;
import com.b3dgs.voltagedamper.power.PowerGrid;

/**
 * Draws a board under its view: the bench, the board and its components with their relief, the lights, then the
 * pulses of current, which glow over the lights.
 */
public final class BoardPainter
{
    /** Layer of the board. */
    public static final int LAYER_BOARD = 0;
    /** Layer of the components. */
    public static final int LAYER_PARTS = 1;
    /** Layer of the dark out of the field of power. */
    public static final int LAYER_FIELD = 2;
    /** Layer of the units, over the dark so that they are always seen, the last one the lights reach. */
    public static final int LAYER_UNITS = 3;
    /** Layer of what glows. */
    public static final int LAYER_GLOW = 4;
    /** Layer of what the player points at. */
    public static final int LAYER_MARKS = 5;
    /** Color of the bench around the board. */
    private static final int BENCH = 0xFF1B1F26;
    /** Light of the whole scene. */
    private static final int AMBIENT = 0x747C88;
    /** Color of the lamp over the view. */
    private static final int LAMP = 0xFFF4E0;
    /** Strength of the lamp. */
    private static final float LAMP_INTENSITY = 0.85F;
    /** Radius of the lamp, as a share of the largest side of the view. */
    private static final double LAMP_RADIUS = 0.8;
    /** Height of the lamp, as a share of its radius: low, so that the relief shows. */
    private static final double LAMP_HEIGHT = 0.22;
    /** How far the lamp drifts from the center of the view, as a share of its sides. */
    private static final double LAMP_DRIFT = 0.22;
    /** Turn of the lamp around the center of the view, in degrees per second. */
    private static final double LAMP_TURN = 14.0;
    /** Colors of the lights of the diodes that light, in turn. */
    private static final int[] LED_COLORS = {0x50FF70, 0xFF5040, 0xFFC040};
    /** Radius of the light of a diode, in cells. */
    private static final double LED_RADIUS = 4.5;
    /** Beat of the light of a diode, in degrees per second. */
    private static final double LED_BEAT = 260.0;
    /** What each diode adds to the start of its beat, in degrees. */
    private static final double LED_SHIFT = 97.0;
    /** Color of the light of a large component. */
    private static final int CORE_COLOR = 0x60B0FF;
    /** Radius of the light of a large component, in cells. */
    private static final double CORE_RADIUS = 7.0;
    /** Beat of the light of a large component, in degrees per second. */
    private static final double CORE_BEAT = 120.0;
    /** Height of the small lights, in pixels of the pictures. */
    private static final float SMALL_HEIGHT = 40.0F;
    /** Height of the light of a large component, in pixels of the pictures. */
    private static final float CORE_HEIGHT = 80.0F;
    /** Color of a pulse of power. */
    private static final int POWER = 0xFFFFB040;
    /** Color of a pulse of signal. */
    private static final int SIGNAL = 0xFF50E0FF;
    /** Color of the heart of a pulse. */
    private static final int HEART = 0xFFFFFFFF;
    /** Width of the glow of a pulse of power, in cells. */
    private static final double POWER_GLOW = 1.5;
    /** Width of the glow of a pulse of signal, in cells. */
    private static final double SIGNAL_GLOW = 0.9;
    /** Width of the heart of a pulse, as a share of its glow. */
    private static final double HEART_GLOW = 0.35;
    /** Number of glows of the trail of a pulse, its head included. */
    private static final int TRAIL = 3;
    /** Distance between two glows of a trail, in cells. */
    private static final double TRAIL_STEP = 0.4;
    /** What each glow of a trail keeps of the opacity of the one before. */
    private static final double TRAIL_FADE = 0.55;
    /** Side of the picture of a square of the board, in pixels. */
    private static final int SIDE = BoardTextures.CHUNK_PIXELS;
    /** Half, to center and to bring a sine between 0 and 1. */
    private static final double HALF = 0.5;
    /** Weakest light of a diode. */
    private static final double LED_LOW = 0.35;
    /** Weakest light of a large component. */
    private static final double CORE_LOW = 0.25;
    /** Strongest light of a large component. */
    private static final double CORE_HIGH = 0.6;
    /** Center of the glow, in pixels. */
    private static final float GLOW_CENTER = (float) (BoardTextures.GLOW_SIZE / 2.0);
    /** A quarter turn, in degrees. */
    private static final float QUARTER = 90.0F;
    /** A footprint at least this wide holds a large component, in cells. */
    private static final int LARGE = 4;
    /** Name of the component that lights. */
    private static final String LED = "led";

    /** The board. */
    private final Board board;
    /** The grid of power. */
    private final PowerGrid grid;
    /** The textures. */
    private final BoardTextures textures;
    /** The shapes. */
    private final Shapes shapes;
    /** The pictures of the components in place, in their order. */
    private final PartPicture[] pictures;

    /**
     * Create the painter.
     * 
     * @param board The board.
     * @param grid The grid of power, which lights its components.
     * @param textures The textures of the board.
     * @param shapes The shapes, closed by their owner.
     */
    public BoardPainter(Board board, PowerGrid grid, BoardTextures textures, Shapes shapes)
    {
        super();
        this.board = board;
        this.grid = grid;
        this.textures = textures;
        this.shapes = shapes;
        final List<Placement> placements = board.placements();
        pictures = new PartPicture[placements.size()];
        for (int i = 0; i < pictures.length; i++)
        {
            pictures[i] = textures.getPart(placements.get(i).part());
        }
    }

    /**
     * Add the board to the commands, whose viewport is the one of the view.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param pulses The pulses of current.
     * @param time The simulated time, in seconds.
     */
    public void render(CommandBuffer commands, BoardView view, Pulses pulses, double time)
    {
        shapes.color(BENCH).layer(LAYER_BOARD).blend(BlendMode.NORMAL);
        shapes.fillRectangle(commands,
                             0.0F,
                             0.0F,
                             (float) (view.getCellsWide() * BoardView.ART),
                             (float) (view.getCellsHigh() * BoardView.ART));
        for (int row = 0; row < textures.getRows(); row++)
        {
            for (int column = 0; column < textures.getColumns(); column++)
            {
                commands.add(textures.getChunk(column, row), 0, 0, SIDE, SIDE)
                        .position(view.toViewX((double) column * BoardTextures.CHUNK),
                                  view.toViewY(board.height() - (double) row * BoardTextures.CHUNK))
                        .normalMap(textures.getRelief(column, row))
                        .layer(LAYER_BOARD);
            }
        }
        final List<Placement> placements = board.placements();
        for (int i = 0; i < pictures.length; i++)
        {
            final PartPicture picture = pictures[i];
            final Footprint footprint = placements.get(i).footprint();
            commands.add(textures.getSheet(), picture.x(), picture.y(), picture.width(), picture.height())
                    .pivot((float) (picture.width() / 2.0), (float) (picture.height() / 2.0))
                    .position(view.toViewX(footprint.getCenterX()), view.toViewY(footprint.getCenterY()))
                    .rotation(footprint.turned() ? QUARTER : 0.0F)
                    .normalMap(textures.getSheetRelief())
                    .layer(LAYER_PARTS);
        }
        light(commands, view, time);
        for (int i = 0; i < pulses.size(); i++)
        {
            if (pulses.isRunning(i) && grid.isLive(i))
            {
                glow(commands, view, pulses, i);
            }
        }
    }

    /**
     * Add the lights: the lamp that drifts over the view, and those of the powered components that light.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param time The simulated time, in seconds.
     */
    private void light(CommandBuffer commands, BoardView view, double time)
    {
        commands.lighting(LAYER_UNITS, AMBIENT);
        final double wide = view.getCellsWide() * BoardView.ART;
        final double high = view.getCellsHigh() * BoardView.ART;
        final double radius = Math.max(wide, high) * LAMP_RADIUS;
        commands.light((float) (wide * (HALF + LAMP_DRIFT * Angles.cos(time * LAMP_TURN))),
                       (float) (high * (HALF + LAMP_DRIFT * Angles.sin(time * LAMP_TURN))),
                       (float) radius,
                       LAMP,
                       LAMP_INTENSITY)
                .lightHeight((float) (radius * LAMP_HEIGHT));
        final List<Placement> placements = board.placements();
        int leds = 0;
        for (int i = 0; i < pictures.length; i++)
        {
            final Placement placement = placements.get(i);
            final Footprint footprint = placement.footprint();
            if (!grid.isPowered(i))
            {
                continue;
            }
            if (LED.equals(placement.part()))
            {
                final double beat = HALF + HALF * Angles.sin(time * LED_BEAT + leds * LED_SHIFT);
                commands.light(view.toViewX(footprint.getCenterX()),
                               view.toViewY(footprint.getCenterY()),
                               (float) (LED_RADIUS * BoardView.ART),
                               LED_COLORS[leds % LED_COLORS.length],
                               (float) (LED_LOW + (1.0 - LED_LOW) * beat))
                        .lightHeight(SMALL_HEIGHT);
                leds++;
            }
            else if (footprint.width() >= LARGE)
            {
                final double beat = HALF + HALF * Angles.sin(time * CORE_BEAT + i * LED_SHIFT);
                commands.light(view.toViewX(footprint.getCenterX()),
                               view.toViewY(footprint.getCenterY()),
                               (float) (CORE_RADIUS * BoardView.ART),
                               CORE_COLOR,
                               (float) (CORE_LOW + (CORE_HIGH - CORE_LOW) * beat))
                        .lightHeight(CORE_HEIGHT);
            }
        }
    }

    /**
     * Add the glows of a pulse: its trail, then its heart.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param pulses The pulses of current.
     * @param pulse The rank of the pulse.
     */
    private void glow(CommandBuffer commands, BoardView view, Pulses pulses, int pulse)
    {
        final boolean power = pulses.isPower(pulse);
        final double scale = (power ? POWER_GLOW : SIGNAL_GLOW) * BoardView.ART / BoardTextures.GLOW_SIZE;
        double alpha = 1.0;
        for (int i = 0; i < TRAIL; i++)
        {
            final double behind = Math.min(i * TRAIL_STEP, pulses.getDistance(pulse));
            add(commands, view, pulses.getX(pulse, behind), pulses.getY(pulse, behind), scale);
            commands.tint(power ? POWER : SIGNAL).alpha((float) alpha);
            alpha *= TRAIL_FADE;
        }
        add(commands, view, pulses.getX(pulse, 0.0), pulses.getY(pulse, 0.0), scale * HEART_GLOW);
        commands.tint(HEART);
    }

    /**
     * Add a glow.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param cellX The cell of its center, horizontally.
     * @param cellY The cell of its center, vertically.
     * @param scale Its scale.
     */
    private void add(CommandBuffer commands, BoardView view, double cellX, double cellY, double scale)
    {
        commands.add(textures.getGlow(), 0, 0, BoardTextures.GLOW_SIZE, BoardTextures.GLOW_SIZE)
                .pivot(GLOW_CENTER, GLOW_CENTER)
                .position(view.toViewX(cellX), view.toViewY(cellY))
                .scale((float) scale, (float) scale)
                .blend(BlendMode.ADDITIVE)
                .layer(LAYER_GLOW);
    }
}
