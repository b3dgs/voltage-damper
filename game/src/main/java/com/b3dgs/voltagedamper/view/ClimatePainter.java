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

import com.b3dgs.lionengine.graphics.Argb;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.board.Zone;
import com.b3dgs.voltagedamper.climate.Climate;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.Upgrade;
import com.b3dgs.voltagedamper.world.Colony;
import com.b3dgs.voltagedamper.world.World;

/**
 * Draws the climate of the board: drops where there is water, a glow where it is hot, every temperature around the
 * Thermistors of the player with the highest in a number, and the lit places once the units of the player charge there.
 */
final class ClimatePainter
{
    /** Side of a cell in the tile of the drops, in pixels. */
    private static final int CELL = BoardView.ART;
    /** Center of a cell. */
    private static final double CENTER = 0.5;
    /** The least water that shows. */
    private static final double DRY = 0.05;
    /** The temperature the glow of the heat begins at. */
    private static final double WARM = 48.0;
    /** Degrees from there to the whole glow. */
    private static final double RANGE = 70.0;
    /** The strongest glow of a cell. */
    private static final double GLOW = 0.42;
    /** Color of the glow where it begins. */
    private static final int GLOW_LOW = 0xFFE03008;
    /** Color of the whole glow. */
    private static final int GLOW_HIGH = 0xFFFFA040;
    /** Width of the glow of a cell, in cells. */
    private static final double GLOW_SIZE = 2.6;
    /** The colors a Thermistor shows, from the coldest. */
    private static final int[] SCALE = {0xFF2050FF, 0xFF20C0D0, 0xFF50E040, 0xFFFFD020, 0xFFFF6010, 0xFFFF2018};
    /** Degrees from one of these colors to the next. */
    private static final double STEP = 15.0;
    /** Strength of the coldest of these colors. */
    private static final double SHOWN_LOW = 0.07;
    /** Strength of the hottest. */
    private static final double SHOWN_HIGH = 0.26;
    /** Width of one of these, in cells. */
    private static final double SHOWN_SIZE = 2.4;
    /** Digits of a temperature. */
    private static final int DIGITS = 3;
    /** Height of these digits, in cells. */
    private static final double LETTERS = 0.55;
    /** Distance from the center of a Thermistor up to its number, in cells. */
    private static final double NUMBER_UP = 1.3;
    /** Color of a temperature that wears no component. */
    private static final int CALM = 0xFF70E070;
    /** Color of a lit place. */
    private static final int LIGHT = 0xFFFFE090;
    /** Strength of a lit place. */
    private static final double LIT = 0.3;
    /** Center of the glow, in pixels. */
    private static final float GLOW_CENTER = (float) (BoardTextures.GLOW_SIZE / 2.0);

    /** The board. */
    private final Board board;
    /** The climate. */
    private final Climate climate;
    /** What the player has. */
    private final Colony player;
    /** The textures. */
    private final BoardTextures textures;
    /** The painter of the numbers. */
    private final Display display;

    /**
     * Create the painter.
     * 
     * @param board The board.
     * @param world The match.
     * @param textures The textures, with the shapes.
     */
    ClimatePainter(Board board, World world, BoardTextures textures)
    {
        super();
        this.board = board;
        this.textures = textures;
        climate = world.getClimate();
        player = world.getColony(Side.PLAYER);
        display = new Display(textures, textures.getShapes(), BoardPainter.LAYER_MARKS);
    }

    /**
     * Get a part of a range.
     * 
     * @param value The value, from the start of the range.
     * @param range The range.
     * @return The part, from 0 to 1.
     */
    private static double getPart(double value, double range)
    {
        return value <= 0.0 ? 0.0 : Math.min(1.0, value / range);
    }

    /**
     * Get the color a Thermistor shows a temperature with.
     * 
     * @param temperature The temperature in degrees.
     * @return The color.
     */
    static int getColor(double temperature)
    {
        final double place = getPart(temperature - Climate.AMBIENT, STEP * (SCALE.length - 1)) * (SCALE.length - 1);
        final int low = Math.min((int) place, SCALE.length - 2);
        return Theme.opaque(Argb.mix(SCALE[low], SCALE[low + 1], place - low));
    }

    /**
     * Add the drops on the board and the heat to the commands, whose viewport is the one of the view, once the board
     * is there and before its components.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     */
    void render(CommandBuffer commands, BoardView view)
    {
        for (int y = 0; y < board.height(); y++)
        {
            for (int x = 0; x < board.width(); x++)
            {
                if (view.isSeen(x + CENTER, y + CENTER, GLOW_SIZE))
                {
                    renderWater(commands, view, x, y);
                    renderHeat(commands, view, x, y);
                }
            }
        }
        if (player.hasUpgrade(Upgrade.PHOTOCELLS))
        {
            renderLight(commands, view);
        }
        final PowerGrid grid = player.getGrid();
        for (int i = 0; i < grid.size(); i++)
        {
            if (grid.getKind(i) == ComponentKind.THERMISTOR && grid.isPowered(i))
            {
                renderThermistor(commands, view, grid.getX(i), grid.getY(i));
            }
        }
    }

    /**
     * Add the drops of a cell.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param x The cell, horizontally.
     * @param y The cell, vertically.
     */
    private void renderWater(CommandBuffer commands, BoardView view, int x, int y)
    {
        final double water = climate.getWater(x + CENTER, y + CENTER);
        if (water > DRY)
        {
            commands.add(textures.getDrops(), x % 2 * CELL, (1 - y % 2) * CELL, CELL, CELL)
                    .position(view.toViewX(x), view.toViewY(y + 1.0))
                    .normalMap(textures.getDropsRelief())
                    .alpha((float) water)
                    .layer(BoardPainter.LAYER_BOARD);
        }
    }

    /**
     * Add the glow of the heat of a cell.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param x The cell, horizontally.
     * @param y The cell, vertically.
     */
    private void renderHeat(CommandBuffer commands, BoardView view, int x, int y)
    {
        final double part = getPart(climate.getTemperature(x + CENTER, y + CENTER) - WARM, RANGE);
        if (part > 0.0)
        {
            final int color = Theme.opaque(Argb.mix(GLOW_LOW, GLOW_HIGH, part));
            glow(commands, view, x + CENTER, y + CENTER, GLOW_SIZE, color, part * GLOW);
        }
    }

    /**
     * Add the lit places.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     */
    private void renderLight(CommandBuffer commands, BoardView view)
    {
        for (final Zone window : climate.getWindows())
        {
            glow(commands, view, window.x(), window.y(), 2.0 * window.radius(), LIGHT, LIT);
        }
        final PowerGrid grid = player.getGrid();
        for (int i = 0; i < grid.size(); i++)
        {
            if (climate.isLamp(i))
            {
                glow(commands, view, grid.getX(i), grid.getY(i), 2.0 * Climate.LAMP, LIGHT, LIT);
            }
        }
    }

    /**
     * Add the temperatures around a Thermistor, and the highest in a number.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param centerX Its center, horizontally, in cells.
     * @param centerY Its center, vertically, in cells.
     */
    private void renderThermistor(CommandBuffer commands, BoardView view, double centerX, double centerY)
    {
        final double reach = ComponentKind.THERMISTOR.getReach();
        double most = 0.0;
        for (double y = Math.floor(centerY - reach) + CENTER; y < centerY + reach; y += 1.0)
        {
            for (double x = Math.floor(centerX - reach) + CENTER; x < centerX + reach; x += 1.0)
            {
                final boolean on = x > 0.0 && y > 0.0 && x < board.width() && y < board.height();
                if (on && (x - centerX) * (x - centerX) + (y - centerY) * (y - centerY) <= reach * reach)
                {
                    final double temperature = climate.getTemperature(x, y);
                    most = Math.max(most, temperature);
                    final double part = getPart(temperature - Climate.AMBIENT, STEP * SCALE.length);
                    final double strength = SHOWN_LOW + (SHOWN_HIGH - SHOWN_LOW) * part;
                    glow(commands, view, x, y, SHOWN_SIZE, getColor(temperature), strength);
                }
            }
        }
        final double size = LETTERS * BoardView.ART;
        display.renderNumber(commands,
                             (int) most,
                             DIGITS,
                             0,
                             view.toViewX(centerX) - Display.getWidth(DIGITS, size) / 2.0,
                             view.toViewY(centerY + NUMBER_UP) - size / 2.0,
                             size,
                             most >= Climate.HOT ? Display.ALERT : CALM);
    }

    /**
     * Add a glow.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param x Its center, horizontally, in cells.
     * @param y Its center, vertically, in cells.
     * @param size Its width, in cells.
     * @param color Its color.
     * @param strength Its strength, from 0 to 1.
     */
    private void glow(CommandBuffer commands,
                      BoardView view,
                      double x,
                      double y,
                      double size,
                      int color,
                      double strength)
    {
        final float scale = (float) (size * BoardView.ART / BoardTextures.GLOW_SIZE);
        commands.add(textures.getGlow(), 0, 0, BoardTextures.GLOW_SIZE, BoardTextures.GLOW_SIZE)
                .pivot(GLOW_CENTER, GLOW_CENTER)
                .position(view.toViewX(x), view.toViewY(y))
                .scale(scale, scale)
                .tint(color)
                .alpha((float) strength)
                .blend(BlendMode.ADDITIVE)
                .layer(BoardPainter.LAYER_FIELD);
    }
}
