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

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.power.Layout;
import com.b3dgs.voltagedamper.roster.UnitKind;
import com.b3dgs.voltagedamper.world.Unit;
import com.b3dgs.voltagedamper.world.World;

/**
 * The interface over the board, at the same size on the frame whatever the zoom: the small map of the board with its
 * units and the frame of the view, which a pointer moves, the gauge of the zoom, the key that changes the theme,
 * in the colors of the next one, the one that selects the army and the one of the Smelters, all in the cases of small
 * displays. Its sizes are those of a frame {@value BoardView#REFERENCE_HEIGHT} pixels high, and grow with the frame.
 */
public final class Hud
{
    /** Layer of the interface, over everything of the board. */
    public static final int LAYER = 6;
    /** Width of the reference frame, in pixels. */
    private static final int REFERENCE_WIDTH = 1280;
    /** Distance from the edges of the frame, in reference pixels. */
    private static final double EDGE = 14.0;
    /** Space between a panel and what it holds, in reference pixels. */
    private static final double PADDING = Display.BORDER;
    /** Width of the gauge of the zoom, in reference pixels. */
    private static final double GAUGE_WIDTH = 10.0;
    /** Width of the lines, in reference pixels. */
    private static final double LINE = 1.5;
    /** Segments of the gauge of the zoom. */
    private static final int SEGMENTS = 20;
    /** Length of the marks of the default zoom on each side of the gauge, in reference pixels. */
    private static final double MARK = 4.0;
    /** Color of the metal of the key of the themes. */
    private static final int METAL = 0xFF9A9EA6;
    /** Side of the light of the key of the themes, as a share of the one of the key. */
    private static final double LIGHT = 0.3;
    /** Color of the frame of the view on the map. */
    private static final int FRAME = 0xFFFFFFFF;
    /** Side of the button of the themes, in reference pixels: what a finger needs. */
    private static final double BUTTON = 44.0;
    /** Width of the button of the Smelters, the picture then the mode, in reference pixels. */
    static final double WIDE_BUTTON = 120.0;
    /** Color of a unit out of the field of power on the map. */
    private static final int OUT = 0xFFFFB030;
    /** Side of a unit on the map, in reference pixels. */
    private static final double DOT = 5.0;

    /** The board. */
    private final Board board;
    /** The match played on the board. */
    private final World world;
    /** The textures. */
    private final BoardTextures textures;
    /** The shapes. */
    private final Shapes shapes;
    /** The color of the lit segments. */
    private final int lit;
    /** The theme the button changes to. */
    private final Theme next;
    /** The painter of the displays. */
    private final Display display;
    /** The place of the button of the reset. */
    private final ResetButton reset = new ResetButton();
    /** The left of the button of the themes on the frame, in pixels. */
    private double buttonX;
    /** The top of the button of the themes on the frame, in pixels. */
    private double buttonY;
    /** Pixels of the frame per reference pixel. */
    private double unit = 1.0;
    /** The left of the map on the frame, in pixels. */
    private double mapX;
    /** The top of the map on the frame, in pixels. */
    private double mapY;
    /** The width of the map on the frame, in pixels. */
    private double mapWidth;
    /** The height of the map on the frame, in pixels. */
    private double mapHeight;

    /**
     * Create the interface, laid out for the reference frame.
     * 
     * @param board The board.
     * @param world The match played on it.
     * @param textures Its textures.
     * @param shapes The shapes, closed by their owner.
     * @param theme The theme of the colors.
     * @param next The theme the button changes to.
     */
    public Hud(Board board, World world, BoardTextures textures, Shapes shapes, Theme theme, Theme next)
    {
        super();
        this.board = board;
        this.world = world;
        this.textures = textures;
        this.shapes = shapes;
        display = new Display(textures, shapes, LAYER);
        lit = Theme.opaque(theme.display());
        this.next = next;
        resize(REFERENCE_WIDTH, BoardView.REFERENCE_HEIGHT);
    }

    /**
     * Lay the interface out for a frame: it takes its sizes from the height, and stands at the bottom left,
     * but the button of the reset, under the counters.
     * 
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     */
    public void resize(int width, int height)
    {
        reset.resize(width, height);
        unit = Math.max(1, height) / (double) BoardView.REFERENCE_HEIGHT;
        mapWidth = board.width() * BoardTextures.MAP_SCALE * unit;
        mapHeight = board.height() * BoardTextures.MAP_SCALE * unit;
        mapX = (EDGE + PADDING) * unit;
        mapY = height - (EDGE + PADDING) * unit - mapHeight;
        buttonX = mapX + mapWidth + (EDGE + EDGE + PADDING + GAUGE_WIDTH) * unit + 2.0 * PADDING * unit;
        buttonY = height - EDGE * unit - BUTTON * unit;
    }

    /**
     * Check if a point of the frame is on the map.
     * 
     * @param frameX The point, horizontally.
     * @param frameY The point, vertically.
     * @return <code>true</code> if it is on the map.
     */
    public boolean isOnMap(double frameX, double frameY)
    {
        return frameX >= mapX && frameX < mapX + mapWidth && frameY >= mapY && frameY < mapY + mapHeight;
    }

    /**
     * Check if a point of the frame is on the button that changes the theme.
     * 
     * @param frameX The point, horizontally.
     * @param frameY The point, vertically.
     * @return <code>true</code> if it is on the button.
     */
    public boolean isOnThemeButton(double frameX, double frameY)
    {
        final double side = BUTTON * unit;
        return frameX >= buttonX && frameX < buttonX + side && frameY >= buttonY && frameY < buttonY + side;
    }

    /**
     * Check if a point of the frame is on the button that selects the army.
     * 
     * @param frameX The point, horizontally.
     * @param frameY The point, vertically.
     * @return <code>true</code> if it is on the button.
     */
    public boolean isOnArmyButton(double frameX, double frameY)
    {
        return isOnThemeButton(frameX - (BUTTON + EDGE) * unit, frameY);
    }

    /**
     * Check if a point of the frame is on the button that changes the mode of the Smelters.
     * 
     * @param frameX The point, horizontally.
     * @param frameY The point, vertically.
     * @return <code>true</code> if it is on the button.
     */
    public boolean isOnSmeltersButton(double frameX, double frameY)
    {
        final double left = getLeft(HudButton.SMELTERS);
        final boolean across = frameX >= left && frameX < left + WIDE_BUTTON * unit;
        return across && frameY >= buttonY && frameY < buttonY + BUTTON * unit;
    }

    /**
     * Check if a point of the frame is on the button that resets, which shows while something is tripped.
     * 
     * @param frameX The point, horizontally.
     * @param frameY The point, vertically.
     * @return <code>true</code> if it is on the button.
     */
    public boolean isOnResetButton(double frameX, double frameY)
    {
        return world.getColony(Side.PLAYER).getBreaker().isTripped() && reset.contains(frameX, frameY);
    }

    /**
     * Find the button at a point of the frame, among those that show.
     * 
     * @param frameX The point, horizontally.
     * @param frameY The point, vertically.
     * @return The button, <code>null</code> if none.
     */
    public HudButton findButton(double frameX, double frameY)
    {
        final HudButton found;
        if (isOnThemeButton(frameX, frameY))
        {
            found = HudButton.THEME;
        }
        else if (isOnArmyButton(frameX, frameY))
        {
            found = HudButton.ARMY;
        }
        else if (isOnSmeltersButton(frameX, frameY))
        {
            found = HudButton.SMELTERS;
        }
        else
        {
            found = isOnResetButton(frameX, frameY) ? HudButton.RESET : null;
        }
        return found;
    }

    /**
     * Check if a button shows: the one that resets does only while something is tripped.
     * 
     * @param button The button.
     * @return <code>true</code> if it shows.
     */
    public boolean isShown(HudButton button)
    {
        return button != HudButton.RESET || world.getColony(Side.PLAYER).getBreaker().isTripped();
    }

    /**
     * Get the left of a button.
     * 
     * @param button The button.
     * @return The place in pixels.
     */
    double getLeft(HudButton button)
    {
        return switch (button)
        {
            case THEME -> buttonX;
            case ARMY -> buttonX + (BUTTON + EDGE) * unit;
            case SMELTERS -> buttonX + 2.0 * (BUTTON + EDGE) * unit;
            case RESET -> reset.getX();
        };
    }

    /**
     * Get the width of a button.
     * 
     * @param button The button.
     * @return The width in pixels.
     */
    double getWidth(HudButton button)
    {
        return switch (button)
        {
            case RESET -> reset.getWidth();
            case SMELTERS -> WIDE_BUTTON * unit;
            case THEME, ARMY -> BUTTON * unit;
        };
    }

    /**
     * Get the top of a button.
     * 
     * @param button The button.
     * @return The place in pixels.
     */
    double getTop(HudButton button)
    {
        return button == HudButton.RESET ? reset.getY() : buttonY;
    }

    /**
     * Get the bottom of a button.
     * 
     * @param button The button.
     * @return The place in pixels.
     */
    double getBottom(HudButton button)
    {
        return button == HudButton.RESET ? reset.getY() + reset.getHeight() : buttonY + BUTTON * unit;
    }

    /**
     * Get the size of the interface.
     * 
     * @return The pixels of the frame per reference pixel.
     */
    double getUnit()
    {
        return unit;
    }

    /**
     * Get the place of the button that resets.
     * 
     * @return The button.
     */
    ResetButton getResetButton()
    {
        return reset;
    }

    /**
     * Get the cell of the board shown at a point of the map, horizontally.
     * 
     * @param frameX The point of the frame, horizontally.
     * @return The cell, with its fraction.
     */
    public double toCellX(double frameX)
    {
        return (frameX - mapX) / mapWidth * board.width();
    }

    /**
     * Get the cell of the board shown at a point of the map, vertically.
     * 
     * @param frameY The point of the frame, vertically.
     * @return The cell, with its fraction.
     */
    public double toCellY(double frameY)
    {
        return (1.0 - (frameY - mapY) / mapHeight) * board.height();
    }

    /**
     * Add the interface to the commands, which have no viewport.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     */
    public void render(CommandBuffer commands, BoardView view)
    {
        final double pad = PADDING * unit;
        display.renderCase(commands, mapX - pad, mapY - pad, mapWidth + 2.0 * pad, mapHeight + 2.0 * pad, unit);
        commands.add(textures.getMap(),
                     0,
                     0,
                     board.width() * BoardTextures.MAP_SCALE,
                     board.height() * BoardTextures.MAP_SCALE)
                .position((float) mapX, (float) mapY)
                .scale((float) unit, (float) unit)
                .layer(LAYER);
        final double cell = mapWidth / board.width();
        renderComponents(commands, cell);
        renderUnits(commands, cell);
        final double left = Math.max(mapX, mapX + (view.getCenterX() - view.getCellsWide() / 2.0) * cell);
        final double right = Math.min(mapX + mapWidth, mapX + (view.getCenterX() + view.getCellsWide() / 2.0) * cell);
        final double top = Math.max(mapY,
                                    mapY + (board.height() - view.getCenterY() - view.getCellsHigh() / 2.0) * cell);
        final double bottom = Math.min(mapY + mapHeight,
                                       mapY + (board.height() - view.getCenterY() + view.getCellsHigh() / 2.0) * cell);
        shapes.color(FRAME)
              .width((float) (LINE * unit))
              .rectangle(commands, (float) left, (float) top, (float) (right - left), (float) (bottom - top));
        renderGauge(commands, view);
        renderKey(commands);
        renderUnit(commands, HudButton.ARMY, UnitKind.STATIC);
        renderUnit(commands, HudButton.SMELTERS, UnitKind.SMELTER);
    }

    /**
     * Add a button with the picture of a unit at its left.
     * 
     * @param commands The commands of the frame.
     * @param place The button.
     * @param kind The unit.
     */
    private void renderUnit(CommandBuffer commands, HudButton place, UnitKind kind)
    {
        final double button = BUTTON * unit;
        final double left = getLeft(place);
        final PartPicture picture = textures.getPart(kind.getPart());
        final float scale = (float) (button / picture.width());
        display.renderCase(commands, left, buttonY, getWidth(place), button, unit);
        commands.add(textures.getSheet(), picture.x(), picture.y(), picture.width(), picture.height())
                .position((float) left, (float) buttonY)
                .scale(scale, scale)
                .layer(LAYER);
    }

    /**
     * Add the components of both players to the map.
     * 
     * @param commands The commands of the frame.
     * @param cell The side of a cell on the map, in pixels.
     */
    private void renderComponents(CommandBuffer commands, double cell)
    {
        final Layout layout = world.getLayout();
        for (int i = 0; i < layout.size(); i++)
        {
            if (layout.getSide(i) != null)
            {
                final Footprint footprint = layout.getFootprint(i);
                shapes.color(SideColors.get(layout.getSide(i)))
                      .fillRectangle(commands,
                                     (float) (mapX + footprint.x() * cell),
                                     (float) (mapY + (board.height() - footprint.y() - footprint.height()) * cell),
                                     (float) (footprint.width() * cell),
                                     (float) (footprint.height() * cell));
            }
        }
    }

    /**
     * Add the units of both players to the map.
     * 
     * @param commands The commands of the frame.
     * @param cell The side of a cell on the map, in pixels.
     */
    private void renderUnits(CommandBuffer commands, double cell)
    {
        final double side = DOT * unit;
        for (int i = 0; i < world.getUnitCount(); i++)
        {
            final Unit placed = world.getUnit(i);
            if (!placed.isLost())
            {
                final boolean out = placed.getSide() == Side.PLAYER && !placed.isControlled();
                shapes.color(out ? OUT : SideColors.get(placed.getSide()))
                      .fillRectangle(commands,
                                     (float) (mapX + placed.getX() * cell - side / 2.0),
                                     (float) (mapY + (board.height() - placed.getY()) * cell - side / 2.0),
                                     (float) side,
                                     (float) side);
            }
        }
    }

    /**
     * Add the gauge of the zoom, with the marks of the default one.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     */
    private void renderGauge(CommandBuffer commands, BoardView view)
    {
        final double pad = PADDING * unit;
        final double gaugeX = mapX + mapWidth + (PADDING + EDGE) * unit;
        final double gaugeWidth = GAUGE_WIDTH * unit;
        display.renderCase(commands, gaugeX - pad, mapY - pad, gaugeWidth + 2.0 * pad, mapHeight + 2.0 * pad, unit);
        final double range = Math.log(BoardView.MAX_ZOOM / view.getMinimumZoom());
        final double level = Math.log(view.getZoom() / view.getMinimumZoom()) / range;
        final double marked = Math.log(BoardView.DEFAULT_ZOOM / view.getMinimumZoom()) / range;
        final double mark = mapY + mapHeight - marked * mapHeight;
        display.renderBar(commands,
                          gaugeX,
                          mapY,
                          gaugeWidth,
                          mapHeight,
                          SEGMENTS,
                          Math.max(1, (int) Math.round(level * SEGMENTS)),
                          0,
                          lit);
        final double length = MARK * unit;
        final double thick = LINE * unit;
        display.fill(commands, Display.PRINTED, gaugeX - pad, mark - thick / 2.0, length, thick);
        display.fill(commands, Display.PRINTED, gaugeX + gaugeWidth + pad - length, mark - thick / 2.0, length, thick);
    }

    /**
     * Add the key of the themes: a small board with its light, in the colors of the next theme.
     * 
     * @param commands The commands of the frame.
     */
    private void renderKey(CommandBuffer commands)
    {
        final double pad = PADDING * unit;
        final double button = BUTTON * unit;
        final double inner = button - 2.0 * (pad + pad);
        final double light = inner * LIGHT;
        final double place = (button - light) / 2.0;
        display.renderCase(commands, buttonX, buttonY, button, button, unit);
        display.fill(commands, METAL, buttonX + pad, buttonY + pad, button - 2.0 * pad, button - 2.0 * pad);
        display.fill(commands, Theme.opaque(next.mask()), buttonX + pad + pad, buttonY + pad + pad, inner, inner);
        final int color = Theme.opaque(next.display());
        display.renderLight(commands, buttonX + place, buttonY + place, light, light, color, true);
    }
}
