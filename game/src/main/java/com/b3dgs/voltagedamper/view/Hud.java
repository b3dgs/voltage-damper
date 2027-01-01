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

import com.b3dgs.lionengine.render.BlendMode;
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
 * units and the frame of the view, which a pointer moves, the gauge of the zoom, and the button that changes the
 * theme, in the color of the next one, and the one that selects the army. Its sizes are those of a frame
 * {@value BoardView#REFERENCE_HEIGHT} pixels high, and grow with the frame.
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
    private static final double PADDING = 5.0;
    /** Width of the gauge of the zoom, in reference pixels. */
    private static final double GAUGE_WIDTH = 10.0;
    /** Width of the lines, in reference pixels. */
    private static final double LINE = 1.5;
    /** Color of a panel. */
    private static final int PANEL = 0xD0101418;
    /** Color of the frame of the view on the map. */
    private static final int FRAME = 0xFFFFFFFF;
    /** Side of the button of the themes, in reference pixels: what a finger needs. */
    private static final double BUTTON = 44.0;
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
    /** The theme of the colors. */
    private final Theme theme;
    /** The theme the button changes to. */
    private final Theme next;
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
        this.theme = theme;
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
        shapes.layer(LAYER).blend(BlendMode.NORMAL).width((float) (LINE * unit));
        final double panelHeight = mapHeight + 2.0 * pad;
        panel(commands, mapX - pad, mapY - pad, mapWidth + 2.0 * pad, panelHeight);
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
              .rectangle(commands, (float) left, (float) top, (float) (right - left), (float) (bottom - top));

        final double gaugeX = mapX + mapWidth + (PADDING + EDGE) * unit;
        final double gaugeWidth = GAUGE_WIDTH * unit;
        panel(commands, gaugeX - pad, mapY - pad, gaugeWidth + 2.0 * pad, panelHeight);
        final double range = Math.log(BoardView.MAX_ZOOM / view.getMinimumZoom());
        final double level = Math.log(view.getZoom() / view.getMinimumZoom()) / range * mapHeight;
        final double marked = Math.log(BoardView.DEFAULT_ZOOM / view.getMinimumZoom()) / range;
        final double mark = mapY + mapHeight - marked * mapHeight;
        shapes.color(Theme.opaque(theme.signal()))
              .fillRectangle(commands,
                             (float) gaugeX,
                             (float) (mapY + mapHeight - level),
                             (float) gaugeWidth,
                             (float) level);
        shapes.color(Theme.opaque(theme.power()))
              .line(commands, (float) (gaugeX - pad), (float) mark, (float) (gaugeX + gaugeWidth + pad), (float) mark);

        final double button = BUTTON * unit;
        final double inner = button - 2.0 * (pad + pad);
        panel(commands, buttonX, buttonY, button, button);
        shapes.color(Theme.opaque(next.mask()))
              .fillRectangle(commands,
                             (float) (buttonX + pad + pad),
                             (float) (buttonY + pad + pad),
                             (float) inner,
                             (float) inner);
        renderArmy(commands, button);
    }

    /**
     * Add the button that selects the army.
     * 
     * @param commands The commands of the frame.
     * @param button Its side, in pixels.
     */
    private void renderArmy(CommandBuffer commands, double button)
    {
        final double army = buttonX + button + EDGE * unit;
        final PartPicture picture = textures.getPart(UnitKind.STATIC.getPart());
        final float scale = (float) (button / picture.width());
        panel(commands, army, buttonY, button, button);
        commands.add(textures.getSheet(), picture.x(), picture.y(), picture.width(), picture.height())
                .position((float) army, (float) buttonY)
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
     * Add a panel: its background and its border.
     * 
     * @param commands The commands of the frame.
     * @param x The left, in pixels.
     * @param y The top, in pixels.
     * @param width The width, in pixels.
     * @param height The height, in pixels.
     */
    private void panel(CommandBuffer commands, double x, double y, double width, double height)
    {
        shapes.color(PANEL).fillRectangle(commands, (float) x, (float) y, (float) width, (float) height);
        shapes.color(Theme.opaque(theme.accent()))
              .rectangle(commands, (float) x, (float) y, (float) width, (float) height);
    }
}
