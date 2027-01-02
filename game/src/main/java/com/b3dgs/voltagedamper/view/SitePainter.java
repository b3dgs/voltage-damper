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
import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.effect.Shaders;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.UnitKind;
import com.b3dgs.voltagedamper.strings.Strings;
import com.b3dgs.voltagedamper.world.Colony;
import com.b3dgs.voltagedamper.world.Site;
import com.b3dgs.voltagedamper.world.Unit;
import com.b3dgs.voltagedamper.world.Workshop;
import com.b3dgs.voltagedamper.world.World;

/**
 * Draws what the player builds and extracts: the corners of the footprints that can take a component, the components
 * being soldered, the copper left in the chips, the units being made, the sparks of the units at work, and the lights
 * of the components.
 */
final class SitePainter
{
    /** Color of a footprint that can take a component. */
    private static final int FREE = 0xFF60F0FF;
    /** Color of the copper: the corners of a chip that holds some, its name, and the drops. */
    private static final int COPPER = 0xFFFFA060;
    /** Color of the work done. */
    private static final int DONE = 0xFFFFE070;
    /** Color behind the work done. */
    private static final int BACK = 0xC0101418;
    /** Color of the sparks of a Solderer. */
    private static final int SPARK = 0xFFFFF0B0;
    /** Color of the melt of a Smelter. */
    private static final int MELT = 0xFFFF8020;
    /** Weakest light of a unit at work. */
    private static final double FAINT = 0.3;
    /** Opacity of the corners of a footprint while no Solderer is selected. */
    private static final double CALM = 0.35;
    /** Beat of the corners while a Solderer is selected, in degrees per second. */
    private static final double BEAT = 220.0;
    /** Beat of the sparks, in degrees per second. */
    private static final double FLICKER = 1_500.0;
    /** What each unit adds to the start of its beat, in degrees. */
    private static final double SHIFT = 97.0;
    /** Width of the lines, in pixels of the pictures. */
    private static final float LINE = 5.0F;
    /** Length of a side of a corner, in cells. */
    private static final double CORNER = 0.35;
    /** Distance from a footprint to its corners, in cells. */
    private static final double AROUND = 0.08;
    /** Height of a gauge, in cells. */
    private static final double GAUGE = 0.16;
    /** Distance from a footprint up to its gauge, in cells. */
    private static final double GAUGE_UP = 0.3;
    /** Digits of the copper left. */
    private static final int DIGITS = 5;
    /** Height of the digits of the copper left, in cells. */
    private static final double LETTERS = 0.55;
    /** Distance from the bottom of a chip up to its number, in cells. */
    private static final double COPPER_UP = 1.1;
    /** Height of the letters of the name of the copper, in cells. */
    private static final double NAME = 0.32;
    /** The widest name of the copper, in cells: its letters get smaller beyond. */
    private static final double NAME_WIDTH = 2.6;
    /** Distance from the top of a chip down to the name of the copper, in cells. */
    private static final double NAME_DOWN = 0.75;
    /** Drops of copper that go to a Smelter at once. */
    private static final int DROPS = 3;
    /** Times a drop goes to its Smelter in a second. */
    private static final double DROP_RATE = 1.0;
    /** Distance from a Smelter to where its drops come from, in cells. */
    private static final double DROP_FAR = 2.1;
    /** Distance from a Smelter to where its drops end, in cells. */
    private static final double DROP_NEAR = 0.3;
    /** Radius of a drop, in cells. */
    private static final double DROP = 0.15;
    /** Distance from a unit to its sparks, in cells. */
    private static final double TIP = 0.75;
    /** Width of the sparks of a Solderer, in cells. */
    private static final double SPARK_SIZE = 1.3;
    /** Width of the melt of a Smelter, in cells. */
    private static final double MELT_SIZE = 1.7;
    /** The opacity in a color. */
    private static final int ALPHA_SHIFT = 24;
    /** The color without its opacity. */
    private static final int COLOR = 0xFFFFFF;
    /** A quarter turn, in degrees. */
    private static final float QUARTER = 90.0F;
    /** Center of the glow, in pixels. */
    private static final float GLOW_CENTER = (float) (BoardTextures.GLOW_SIZE / 2.0);

    /** The match. */
    private final World world;
    /** The textures. */
    private final BoardTextures textures;
    /** The shapes. */
    private final Shapes shapes;
    /** What the player has. */
    private final Colony player;
    /** The painters of the lights of the components of each player. */
    private final LampPainter[] lamps;
    /** The painter of the copper left. */
    private final Display display;
    /** The font. */
    private final StrokeFont font;
    /** The name of the copper. */
    private final String copperName;
    /** The height of its letters, in pixels of the pictures. */
    private final double copperLetters;
    /** The color of the lit segments. */
    private final int lit;

    /**
     * Create the painter.
     * 
     * @param world The match.
     * @param textures The textures, with the shapes, the font and the glow.
     * @param strings The texts.
     * @param theme The theme of the colors.
     */
    SitePainter(World world, BoardTextures textures, StringTable strings, Theme theme)
    {
        super();
        this.world = world;
        this.textures = textures;
        display = new Display(textures, textures.getShapes(), BoardPainter.LAYER_MARKS);
        lit = Theme.opaque(theme.display());
        font = textures.getFont();
        copperName = strings.get(Strings.COPPER);
        final double letters = NAME * BoardView.ART;
        copperLetters = Math.min(letters,
                                 letters * NAME_WIDTH * BoardView.ART / font.getWidth(copperName, letters));
        shapes = textures.getShapes();
        player = world.getColony(Side.PLAYER);
        lamps = new LampPainter[] {new LampPainter(player, textures),
                                   new LampPainter(world.getColony(Side.OPPONENT), textures)};
    }

    /**
     * Add the sites to the commands, whose viewport is the one of the view.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param marks What the player points at.
     * @param shaders The shaders of the game.
     * @param time The simulated time, in seconds.
     */
    void render(CommandBuffer commands, BoardView view, Marks marks, Shaders shaders, double time)
    {
        final UnitKind selected = marks.getSelected() == World.NONE ? null
                                                                    : world.getUnit(marks.getSelected()).getKind();
        final boolean builds = selected == UnitKind.SOLDERER;
        final boolean extracts = selected == UnitKind.SMELTER || !player.isMiner();
        final double wave = (1.0 + Angles.sin(time * BEAT)) / 2.0;
        final double called = CALM + (1.0 - CALM) * wave;
        renderFootprints(commands, view, shaders, builds ? called : CALM, extracts ? called : CALM);
        renderUnits(commands, view, time);
        for (final LampPainter lamp : lamps)
        {
            lamp.render(commands, view, time);
        }
    }

    /**
     * Add what the footprints can take, hold, or have soldered on them.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param shaders The shaders of the game.
     * @param free The opacity of the corners of those that can take a component.
     * @param copper The opacity of the corners of those whose copper can be extracted.
     */
    private void renderFootprints(CommandBuffer commands, BoardView view, Shaders shaders, double free, double copper)
    {
        final PowerGrid grid = player.getGrid();
        for (int i = 0; i < grid.size(); i++)
        {
            if (player.isBuildable(i))
            {
                renderCorners(commands, view, grid.getFootprint(i), FREE, free);
            }
            else
            {
                renderComponent(commands, view, i, shaders);
                if (player.isMinable(i))
                {
                    renderCorners(commands, view, grid.getFootprint(i), COPPER, copper);
                }
            }
        }
    }

    /**
     * Add the lights of the units at work, and the copper that goes to the Smelters.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param time The simulated time, in seconds.
     */
    private void renderUnits(CommandBuffer commands, BoardView view, double time)
    {
        for (int i = 0; i < world.getUnitCount(); i++)
        {
            if (world.getUnit(i).isWorking() && world.getUnit(i).getFight() == null)
            {
                renderWork(commands, view, world.getUnit(i), (1.0 + Angles.sin(time * FLICKER + i * SHIFT)) / 2.0);
                if (world.getUnit(i).getKind() == UnitKind.SMELTER)
                {
                    renderDrops(commands, view, world.getUnit(i), time);
                }
            }
        }
    }

    /**
     * Add what goes on with a component: its soldering, the unit it makes, or the copper left in it.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param rank The rank of its footprint.
     * @param shaders The shaders of the game.
     */
    private void renderComponent(CommandBuffer commands, BoardView view, int rank, Shaders shaders)
    {
        final Footprint footprint = player.getGrid().getFootprint(rank);
        final Site site = world.getSite(rank);
        final Workshop workshop = player.getWorkshop(rank);
        if (site != null)
        {
            renderSite(commands, view, footprint, site, shaders);
        }
        else if (workshop != null && workshop.getCount() > 0)
        {
            renderGauge(commands, view, footprint, workshop.getProgress());
        }
        else if (world.getDeposit(rank) > 0)
        {
            renderCopper(commands, view, footprint, world.getDeposit(rank));
        }
    }

    /**
     * Add a component being soldered, a ghost that the solder fills as the work goes on, and its gauge.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param footprint Its footprint.
     * @param site The site.
     * @param shaders The shaders of the game.
     */
    private void renderSite(CommandBuffer commands, BoardView view, Footprint footprint, Site site, Shaders shaders)
    {
        final PartPicture picture = textures.getPart(site.getKind().getPart());
        commands.add(textures.getSheet(), picture.x(), picture.y(), picture.width(), picture.height())
                .pivot((float) (picture.width() / 2.0), (float) (picture.height() / 2.0))
                .position(view.toViewX(footprint.getCenterX()), view.toViewY(footprint.getCenterY()))
                .rotation(footprint.turned() ? QUARTER : 0.0F)
                .normalMap(textures.getSheetRelief())
                .layer(BoardPainter.LAYER_PARTS);
        shaders.solder(commands, textures.getNoise(), site.getProgress());
        renderGauge(commands, view, footprint, site.getProgress());
    }

    /**
     * Add the gauge of the work done over a footprint.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param footprint The footprint.
     * @param share The share of the work done.
     */
    private void renderGauge(CommandBuffer commands, BoardView view, Footprint footprint, double share)
    {
        final float x = view.toViewX(footprint.x());
        final float y = view.toViewY(footprint.y() + footprint.height() + GAUGE_UP);
        final double width = (double) footprint.width() * BoardView.ART;
        final float height = (float) (GAUGE * BoardView.ART);
        shapes.layer(BoardPainter.LAYER_MARKS).blend(BlendMode.NORMAL);
        shapes.color(BACK).fillRectangle(commands, x, y, (float) width, height);
        shapes.color(DONE).fillRectangle(commands, x, y, (float) (width * share), height);
    }

    /**
     * Add the corners of a footprint that can take a component, or that holds copper.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param footprint The footprint.
     * @param color The color of the corners.
     * @param opacity The opacity of the corners.
     */
    private void renderCorners(CommandBuffer commands, BoardView view, Footprint footprint, int color, double opacity)
    {
        final double left = footprint.x() - AROUND;
        final double right = footprint.x() + footprint.width() + AROUND;
        final double bottom = footprint.y() - AROUND;
        final double top = footprint.y() + footprint.height() + AROUND;
        final int alpha = (int) Math.round(opacity * (color >>> ALPHA_SHIFT));
        shapes.layer(BoardPainter.LAYER_MARKS)
              .blend(BlendMode.NORMAL)
              .width(LINE)
              .color(alpha << ALPHA_SHIFT | color & COLOR);
        renderCorner(commands, view, left, bottom, CORNER, CORNER);
        renderCorner(commands, view, right, bottom, -CORNER, CORNER);
        renderCorner(commands, view, left, top, CORNER, -CORNER);
        renderCorner(commands, view, right, top, -CORNER, -CORNER);
    }

    /**
     * Add a corner.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param x Its place, horizontally, in cells.
     * @param y Its place, vertically, in cells.
     * @param wide Its side to the right, or to the left below zero, in cells.
     * @param high Its side up, or down below zero, in cells.
     */
    private void renderCorner(CommandBuffer commands, BoardView view, double x, double y, double wide, double high)
    {
        shapes.line(commands, view.toViewX(x), view.toViewY(y), view.toViewX(x + wide), view.toViewY(y));
        shapes.line(commands, view.toViewX(x), view.toViewY(y), view.toViewX(x), view.toViewY(y + high));
    }

    /**
     * Write the copper left in a chip on it, with its name.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param footprint Its footprint.
     * @param copper The copper left.
     */
    private void renderCopper(CommandBuffer commands, BoardView view, Footprint footprint, int copper)
    {
        final double size = LETTERS * BoardView.ART;
        display.renderNumber(commands,
                             copper,
                             DIGITS,
                             0,
                             view.toViewX(footprint.getCenterX()) - Display.getWidth(DIGITS, size) / 2.0,
                             view.toViewY(footprint.y() + COPPER_UP) - size / 2.0,
                             size,
                             lit);
        shapes.layer(BoardPainter.LAYER_MARKS).blend(BlendMode.NORMAL).color(COPPER);
        font.draw(commands,
                  shapes,
                  copperName,
                  view.toViewX(footprint.getCenterX()) - font.getWidth(copperName, copperLetters) / 2.0,
                  view.toViewY(footprint.y() + footprint.height() - NAME_DOWN),
                  copperLetters);
    }

    /**
     * Add the drops of copper that go from what a Smelter works on to the Smelter.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param unit The Smelter.
     * @param time The simulated time, in seconds.
     */
    private void renderDrops(CommandBuffer commands, BoardView view, Unit unit, double time)
    {
        shapes.layer(BoardPainter.LAYER_MARKS).blend(BlendMode.NORMAL).color(COPPER);
        for (int i = 0; i < DROPS; i++)
        {
            final double turn = time * DROP_RATE + i / (double) DROPS;
            final double away = DROP_FAR + (DROP_NEAR - DROP_FAR) * (turn - Math.floor(turn));
            shapes.fillCircle(commands,
                              view.toViewX(unit.getX() + away * unit.getFacingX()),
                              view.toViewY(unit.getY() + away * unit.getFacingY()),
                              (float) (DROP * BoardView.ART));
        }
    }

    /**
     * Add the light of a unit at work, in front of it.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param unit The unit.
     * @param flicker The strength of the light, from 0 to 1.
     */
    private void renderWork(CommandBuffer commands, BoardView view, Unit unit, double flicker)
    {
        final boolean solders = unit.getKind() == UnitKind.SOLDERER;
        final double size = (solders ? SPARK_SIZE : MELT_SIZE) * (FAINT + (1.0 - FAINT) * flicker);
        final float scale = (float) (size * BoardView.ART / BoardTextures.GLOW_SIZE);
        commands.add(textures.getGlow(), 0, 0, BoardTextures.GLOW_SIZE, BoardTextures.GLOW_SIZE)
                .pivot(GLOW_CENTER, GLOW_CENTER)
                .position(view.toViewX(unit.getX() + TIP * unit.getFacingX()),
                          view.toViewY(unit.getY() + TIP * unit.getFacingY()))
                .scale(scale, scale)
                .tint(solders ? SPARK : MELT)
                .blend(BlendMode.ADDITIVE)
                .layer(BoardPainter.LAYER_GLOW);
    }
}
