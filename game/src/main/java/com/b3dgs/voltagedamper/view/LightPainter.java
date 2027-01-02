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

import java.util.HashMap;
import java.util.Map;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Occluder;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.Pulses;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.board.Zone;
import com.b3dgs.voltagedamper.power.Layout;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;
import com.b3dgs.voltagedamper.world.Colony;
import com.b3dgs.voltagedamper.world.Effects;
import com.b3dgs.voltagedamper.world.Unit;
import com.b3dgs.voltagedamper.world.World;

/**
 * Lights the board: the ambient color and the lamp, then the lights of what goes on, which high components and units
 * stop: the light-emitting diodes, the large components, what starts or tripped, the relays, the units at work, and the
 * pulses of current.
 */
final class LightPainter
{
    /** Strength of the lamp. */
    private static final float LAMP_INTENSITY = 0.95F;
    /** Colors of the lights of the diodes that light, in turn. */
    private static final int[] LED_COLORS = {0x50FF70, 0xFF5040, 0xFFC040};
    /** Radius of the light of a diode, in cells. */
    private static final double LED_RADIUS = 5.5;
    /** Beat of the light of a diode, in degrees per second. */
    private static final double LED_BEAT = 260.0;
    /** What each light adds to the start of its beat, in degrees. */
    private static final double SHIFT = 97.0;
    /** Weakest light of a diode. */
    private static final double LED_LOW = 0.45;
    /** Strongest light of a diode. */
    private static final double LED_HIGH = 1.3;
    /** Color of the light of a large component. */
    private static final int CORE_COLOR = 0x60B0FF;
    /** Radius of the light of a large component, in cells. */
    private static final double CORE_RADIUS = 7.0;
    /** Beat of the light of a large component, in degrees per second. */
    private static final double CORE_BEAT = 120.0;
    /** Weakest light of a large component. */
    private static final double CORE_LOW = 0.25;
    /** Strongest light of a large component. */
    private static final double CORE_HIGH = 0.6;
    /** Color of what starts or waits for it. */
    private static final int START_COLOR = 0xFFB030;
    /** Color of what tripped. */
    private static final int TRIPPED_COLOR = 0xFF3020;
    /** Radius of the light of a component that tells its state, in cells. */
    private static final double STATE_RADIUS = 3.5;
    /** Strength of this light. */
    private static final double STATE_INTENSITY = 0.8;
    /** Beat of the light of what tripped, in degrees per second: the one of its lamp. */
    private static final double STATE_BEAT = 540.0;
    /** Color of the sparks of a Solderer. */
    private static final int SPARK_COLOR = 0xFFE8B0;
    /** Color of the melt of a Smelter. */
    private static final int MELT_COLOR = 0xFF8020;
    /** Radius of the light of a unit at work, in cells. */
    private static final double WORK_RADIUS = 6.0;
    /** Strongest light of a unit at work. */
    private static final double WORK_INTENSITY = 1.5;
    /** Weakest light of a unit at work, as a share of its strongest. */
    private static final double WORK_LOW = 0.4;
    /** Beat of the light of a unit at work, in degrees per second: the one of its sparks. */
    private static final double WORK_BEAT = 1_500.0;
    /** Distance from a unit to its light, in cells. */
    private static final double WORK_TIP = 0.75;
    /** Color of the heat of a burst. */
    private static final int HEAT_COLOR = 0xFFA040;
    /** Radius of the light of an arc where it strikes, in cells. */
    private static final double ARC_RADIUS = 4.5;
    /** Strength of this light. */
    private static final double ARC_INTENSITY = 1.3;
    /** Radius of the light of a burst, for each cell of its size. */
    private static final double BURST_RADIUS = 3.0;
    /** Strongest light of a burst. */
    private static final double BURST_INTENSITY = 2.2;
    /** The color without its opacity. */
    private static final int RGB = 0xFFFFFF;
    /** Color of the light through a window of the case. */
    private static final int SUN_COLOR = 0xFFE0A0;
    /** Reach of this light, as a part of the one of the window. */
    private static final double SUN_SPREAD = 1.5;
    /** Strength of this light. */
    private static final double SUN_INTENSITY = 1.1;
    /** Height of this light, in view pixels. */
    private static final float SUN_HEIGHT = 260.0F;
    /** Radius of the light of a pulse, in cells. */
    private static final double PULSE_RADIUS = 2.2;
    /** Strength of the light of a pulse. */
    private static final double PULSE_INTENSITY = 0.75;
    /** Height of the small lights, in pixels of the pictures. */
    private static final float SMALL_HEIGHT = 40.0F;
    /** Height of the light of a large component, in pixels of the pictures. */
    private static final float CORE_HEIGHT = 80.0F;
    /** Size of a small light, for the soft border of the shadows, in pixels of the pictures. */
    private static final float SMALL_SIZE = 14.0F;
    /** What is at least this high stops the small lights, in pixels of the pictures. */
    private static final int HIGH = 18;
    /** What the body of a component leaves of its picture on each side, as a share of it: its margin and its legs. */
    private static final double BORDER = 0.17;
    /** How far out of the view something still stops a light in it, in cells. */
    private static final double MARGIN = 6.0;
    /** A footprint at least this wide holds a large component, in cells. */
    private static final int LARGE = 4;
    /** Name of the component that lights. */
    private static final String LED = "led";
    /** A quarter turn, in degrees. */
    private static final float QUARTER = 90.0F;

    /** The match. */
    private final World world;
    /** The components on the board. */
    private final Layout layout;
    /** What each player has. */
    private final Colony[] colonies;
    /** The textures. */
    private final BoardTextures textures;
    /** The theme of the colors. */
    private final Theme theme;
    /** The lamp. */
    private final Lamp lamp;
    /** What stops the light, by the name of the component or of the unit. */
    private final Map<String, Occluder> bodies = new HashMap<>();

    /**
     * Create the painter.
     * 
     * @param world The match.
     * @param textures The textures.
     * @param theme The theme of the colors.
     * @param lamp The lamp.
     */
    LightPainter(World world, BoardTextures textures, Theme theme, Lamp lamp)
    {
        super();
        this.world = world;
        this.textures = textures;
        this.theme = theme;
        this.lamp = lamp;
        layout = world.getLayout();
        colonies = new Colony[] {world.getColony(Side.PLAYER), world.getColony(Side.OPPONENT)};
    }

    /**
     * Get a beat.
     * 
     * @param turn The turn of the beat, in degrees.
     * @param low Its weakest.
     * @param high Its strongest.
     * @return The strength.
     */
    private static double beat(double turn, double low, double high)
    {
        return low + (high - low) * (1.0 + Angles.sin(turn)) / 2.0;
    }

    /**
     * Get the player of a component, or for one of the device a player that powers it.
     * 
     * @param footprint The rank of its footprint.
     * @return What this player has.
     */
    private Colony getOwner(int footprint)
    {
        final Side side = layout.getSide(footprint);
        final boolean first = side == null ? colonies[0].getGrid().isPowered(footprint) : side == Side.PLAYER;
        return colonies[first ? 0 : 1];
    }

    /**
     * Check if a player powers a component.
     * 
     * @param footprint The rank of its footprint.
     * @return <code>true</code> if one does.
     */
    private boolean isPowered(int footprint)
    {
        return colonies[0].getGrid().isPowered(footprint) || colonies[1].getGrid().isPowered(footprint);
    }

    /**
     * Add the lights and what stops them to the commands, whose viewport is the one of the view.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param pulses The pulses of current.
     * @param time The simulated time, in seconds.
     */
    void render(CommandBuffer commands, BoardView view, Pulses pulses, double time)
    {
        commands.lighting(BoardPainter.LAYER_UNITS, theme.ambient());
        commands.light((float) lamp.getX(), (float) lamp.getY(), (float) lamp.getRadius(), theme.lamp(), LAMP_INTENSITY)
                .lightHeight((float) lamp.getHeight())
                .lightShadows(false);
        for (final Zone window : world.getClimate().getWindows())
        {
            small(commands, view, window.x(), window.y(), window.radius() * SUN_SPREAD, SUN_COLOR, SUN_INTENSITY);
            commands.lightHeight(SUN_HEIGHT).lightShadows(false);
        }
        int leds = 0;
        for (int i = 0; i < layout.size(); i++)
        {
            if (LED.equals(layout.getPart(i)) && isPowered(i))
            {
                final Footprint footprint = layout.getFootprint(i);
                final double strength = beat(time * LED_BEAT + leds * SHIFT, LED_LOW, LED_HIGH);
                final int color = LED_COLORS[leds % LED_COLORS.length];
                small(commands, view, footprint.getCenterX(), footprint.getCenterY(), LED_RADIUS, color, strength);
                leds++;
            }
            else
            {
                renderComponent(commands, view, getOwner(i), i, time);
            }
        }
        renderWork(commands, view, time);
        renderFights(commands, view);
        renderPulses(commands, view, pulses);
        renderBodies(commands, view);
    }

    /**
     * Add the lights of the units at work.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param time The simulated time, in seconds.
     */
    private void renderWork(CommandBuffer commands, BoardView view, double time)
    {
        for (int i = 0; i < world.getUnitCount(); i++)
        {
            final Unit unit = world.getUnit(i);
            if (unit.isWorking() && unit.getFight() == null)
            {
                small(commands,
                      view,
                      unit.getX() + WORK_TIP * unit.getFacingX(),
                      unit.getY() + WORK_TIP * unit.getFacingY(),
                      WORK_RADIUS,
                      unit.getKind() == UnitKind.SOLDERER ? SPARK_COLOR : MELT_COLOR,
                      WORK_INTENSITY * beat(time * WORK_BEAT + i * SHIFT, WORK_LOW, 1.0));
            }
        }
    }

    /**
     * Add the lights of the fights, which fade with what they come from: an arc where it strikes, which nothing stops,
     * and the burst of what is lost, which throws shadows.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     */
    private void renderFights(CommandBuffer commands, BoardView view)
    {
        final Effects effects = world.getEffects();
        for (int i = 0; i < Effects.CAPACITY; i++)
        {
            final double left = effects.getLeft(i);
            final double x = effects.getToX(i);
            final double y = effects.getToY(i);
            if (left > 0.0 && view.isSeen(x, y, MARGIN))
            {
                if (effects.isBurst(i))
                {
                    small(commands, view, x, y, BURST_RADIUS * effects.getSize(i), HEAT_COLOR, BURST_INTENSITY * left);
                }
                else
                {
                    final int color = SideColors.get(effects.getSide(i)) & RGB;
                    small(commands, view, x, y, ARC_RADIUS, color, ARC_INTENSITY * left);
                    commands.lightShadows(false);
                }
            }
        }
    }

    /**
     * Add the lights of the pulses, which nothing stops.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param pulses The pulses of current.
     */
    private void renderPulses(CommandBuffer commands, BoardView view, Pulses pulses)
    {
        for (int i = 0; i < pulses.size(); i++)
        {
            if (pulses.isRunning(i) && (colonies[0].getGrid().isLive(i) || colonies[1].getGrid().isLive(i)))
            {
                small(commands,
                      view,
                      pulses.getX(i, 0.0),
                      pulses.getY(i, 0.0),
                      PULSE_RADIUS,
                      pulses.isPower(i) ? theme.power() : theme.signal(),
                      PULSE_INTENSITY);
                commands.lightShadows(false);
            }
        }
    }

    /**
     * Add the light of a component: of a large one that works, or what tells its state.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param colony What its player has.
     * @param footprint The rank of its footprint.
     * @param time The simulated time, in seconds.
     */
    private static void renderComponent(CommandBuffer commands,
                                        BoardView view,
                                        Colony colony,
                                        int footprint,
                                        double time)
    {
        final PowerGrid grid = colony.getGrid();
        final double x = grid.getX(footprint);
        final double y = grid.getY(footprint);
        if (grid.isTripped(footprint))
        {
            final double strength = beat(time * STATE_BEAT, 0.0, STATE_INTENSITY);
            small(commands, view, x, y, STATE_RADIUS, TRIPPED_COLOR, strength);
            commands.lightShadows(false);
        }
        else if (grid.isPowered(footprint))
        {
            if (colony.getBreaker().isStarting(footprint))
            {
                small(commands, view, x, y, CORE_RADIUS, START_COLOR, 1.0);
                commands.lightShadows(false);
            }
            else if (grid.getFootprint(footprint).width() >= LARGE)
            {
                final double strength = beat(time * CORE_BEAT + footprint * SHIFT, CORE_LOW, CORE_HIGH);
                small(commands, view, x, y, CORE_RADIUS, CORE_COLOR, strength);
                commands.lightHeight(CORE_HEIGHT).lightShadows(false);
            }
            else if (grid.getKind(footprint) == ComponentKind.RELAY)
            {
                small(commands, view, x, y, STATE_RADIUS, SideColors.get(colony.getSide()) & RGB, STATE_INTENSITY);
            }
        }
    }

    /**
     * Add a small light.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param cellX The cell of its center, horizontally.
     * @param cellY The cell of its center, vertically.
     * @param radius Its radius, in cells.
     * @param color Its color.
     * @param strength Its strength.
     */
    private static void small(CommandBuffer commands,
                              BoardView view,
                              double cellX,
                              double cellY,
                              double radius,
                              int color,
                              double strength)
    {
        commands.light(view.toViewX(cellX),
                       view.toViewY(cellY),
                       (float) (radius * BoardView.ART),
                       color,
                       (float) strength)
                .lightHeight(SMALL_HEIGHT)
                .lightSize(SMALL_SIZE);
    }

    /**
     * Add what stops the small lights: the high components and the units in the view or close to it.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     */
    private void renderBodies(CommandBuffer commands, BoardView view)
    {
        for (int i = 0; i < layout.size(); i++)
        {
            final Footprint footprint = layout.getFootprint(i);
            if (!layout.isEmpty(i) && view.isSeen(footprint.getCenterX(), footprint.getCenterY(), MARGIN))
            {
                final Occluder body = getBody(layout.getPart(i));
                if (body.getEdgeCount() > 0)
                {
                    commands.occluder(body,
                                      view.toViewX(footprint.getCenterX()),
                                      view.toViewY(footprint.getCenterY()),
                                      footprint.turned() ? QUARTER : 0.0F);
                }
            }
        }
        for (int i = 0; i < world.getUnitCount(); i++)
        {
            final Unit unit = world.getUnit(i);
            if (!unit.isLost() && view.isSeen(unit.getX(), unit.getY(), MARGIN))
            {
                commands.occluder(getBody(unit.getKind().getPart()),
                                  view.toViewX(unit.getX()),
                                  view.toViewY(unit.getY()),
                                  (float) Math.toDegrees(Math.atan2(unit.getFacingY(), unit.getFacingX())));
            }
        }
    }

    /**
     * Get what stops the light of a component or of a unit, made at the first use.
     * 
     * @param part The name of its picture.
     * @return The shape around its center, without edge for what is too low to stop any.
     */
    private Occluder getBody(String part)
    {
        Occluder body = bodies.get(part);
        if (body == null)
        {
            final PartPicture picture = textures.getPart(part);
            final double wide = picture.width() * (1.0 - 2.0 * BORDER);
            final double high = picture.height() * (1.0 - 2.0 * BORDER);
            body = picture.rise() < HIGH ? new Occluder() : Occluder.rectangle(-wide / 2.0, -high / 2.0, wide, high);
            bodies.put(part, body);
        }
        return body;
    }
}
