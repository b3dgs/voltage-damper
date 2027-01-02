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
import com.b3dgs.voltagedamper.board.Pulses;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.effect.Shaders;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.world.World;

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
    /** Strength of the gloss of the lamp on the board. */
    private static final double BOARD_GLOSS = 0.5;
    /** Strength of the gloss of the lamp on a component. */
    private static final double PART_GLOSS = 0.9;
    /** How far out of the view a component still shows in it, in cells. */
    private static final double MARGIN = 3.0;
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
    /** Center of the glow, in pixels. */
    private static final float GLOW_CENTER = (float) (BoardTextures.GLOW_SIZE / 2.0);
    /** A quarter turn, in degrees. */
    private static final float QUARTER = 90.0F;

    /** The board. */
    private final Board board;
    /** The grid of power of the player. */
    private final PowerGrid grid;
    /** The grid of power of the opponent. */
    private final PowerGrid enemy;
    /** The textures. */
    private final BoardTextures textures;
    /** The shapes. */
    private final Shapes shapes;
    /** The theme of the colors. */
    private final Theme theme;
    /** The lamp. */
    private final Lamp lamp;
    /** The painter of the shadows. */
    private final ShadowPainter shadows;
    /** The painter of the climate. */
    private final ClimatePainter climate;
    /** The painter of the lights. */
    private final LightPainter lights;

    /**
     * Create the painter.
     * 
     * @param board The board.
     * @param world The match, whose grids of power light the components.
     * @param textures The textures of the board.
     * @param shapes The shapes, closed by their owner.
     * @param theme The theme of the colors.
     */
    public BoardPainter(Board board, World world, BoardTextures textures, Shapes shapes, Theme theme)
    {
        super();
        this.board = board;
        grid = world.getColony(Side.PLAYER).getGrid();
        enemy = world.getColony(Side.OPPONENT).getGrid();
        this.textures = textures;
        this.shapes = shapes;
        this.theme = theme;
        lamp = new Lamp();
        climate = new ClimatePainter(board, world, textures);
        shadows = new ShadowPainter(world, textures, lamp);
        lights = new LightPainter(world, textures, theme, lamp);
    }

    /**
     * Add the board to the commands, whose viewport is the one of the view.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param pulses The pulses of current.
     * @param shaders The shaders of the game.
     * @param time The simulated time, in seconds.
     */
    public void render(CommandBuffer commands, BoardView view, Pulses pulses, Shaders shaders, double time)
    {
        lamp.move(view, time);
        shapes.color(Theme.opaque(theme.bench())).layer(LAYER_BOARD).blend(BlendMode.NORMAL);
        shapes.fillRectangle(commands,
                             0.0F,
                             0.0F,
                             (float) (view.getCellsWide() * BoardView.ART),
                             (float) (view.getCellsHigh() * BoardView.ART));
        for (int row = 0; row < textures.getRows(); row++)
        {
            for (int column = 0; column < textures.getColumns(); column++)
            {
                final float x = view.toViewX((double) column * BoardTextures.CHUNK);
                final float y = view.toViewY(board.height() - (double) row * BoardTextures.CHUNK);
                commands.add(textures.getChunk(column, row), 0, 0, SIDE, SIDE)
                        .position(x, y)
                        .normalMap(textures.getRelief(column, row))
                        .layer(LAYER_BOARD);
                shaders.shine(commands,
                              textures.getChunkRelief(column, row),
                              lamp.getX() - x,
                              lamp.getY() - y,
                              lamp.getHeight(),
                              BOARD_GLOSS);
            }
        }
        climate.render(commands, view);
        shadows.renderParts(commands, view);
        for (int i = 0; i < grid.size(); i++)
        {
            if (!grid.isEmpty(i))
            {
                renderPart(commands, view, i, shaders);
            }
        }
        shadows.renderUnits(commands, view);
        lights.render(commands, view, pulses, time);
        for (int i = 0; i < pulses.size(); i++)
        {
            if (pulses.isRunning(i) && (grid.isLive(i) || enemy.isLive(i)))
            {
                glow(commands, view, pulses, i);
            }
        }
    }

    /**
     * Add a component, with its gloss if the view can show it.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param rank The rank of its footprint.
     * @param shaders The shaders of the game.
     */
    private void renderPart(CommandBuffer commands, BoardView view, int rank, Shaders shaders)
    {
        final PartPicture picture = textures.getPart(grid.getPart(rank));
        final Footprint footprint = grid.getFootprint(rank);
        commands.add(textures.getSheet(), picture.x(), picture.y(), picture.width(), picture.height())
                .pivot((float) (picture.width() / 2.0), (float) (picture.height() / 2.0))
                .position(view.toViewX(footprint.getCenterX()), view.toViewY(footprint.getCenterY()))
                .rotation(footprint.turned() ? QUARTER : 0.0F)
                .normalMap(textures.getSheetRelief())
                .layer(LAYER_PARTS);
        if (view.isSeen(footprint.getCenterX(), footprint.getCenterY(), MARGIN))
        {
            shine(commands, view, footprint, grid.getPart(rank), shaders);
        }
    }

    /**
     * Give a component its gloss, from the place of the lamp in its picture.
     * 
     * @param commands The commands of the frame, the component just added.
     * @param view The view.
     * @param footprint Its footprint.
     * @param part The name of its picture.
     * @param shaders The shaders of the game.
     */
    private void shine(CommandBuffer commands,
                       BoardView view,
                       Footprint footprint,
                       String part,
                       Shaders shaders)
    {
        final PartPicture picture = textures.getPart(part);
        final double asideX = lamp.getX() - view.toViewX(footprint.getCenterX());
        final double asideY = lamp.getY() - view.toViewY(footprint.getCenterY());
        final boolean turned = footprint.turned();
        shaders.shine(commands,
                      textures.getPartRelief(part),
                      picture.width() / 2.0 + (turned ? -asideY : asideX),
                      picture.height() / 2.0 + (turned ? asideX : asideY),
                      lamp.getHeight(),
                      PART_GLOSS);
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
        final int current = Theme.opaque(power ? theme.power() : theme.signal());
        final int color = grid.isLive(pulse) ? current : SideColors.OPPONENT;
        double alpha = 1.0;
        for (int i = 0; i < TRAIL; i++)
        {
            final double behind = Math.min(i * TRAIL_STEP, pulses.getDistance(pulse));
            add(commands, view, pulses.getX(pulse, behind), pulses.getY(pulse, behind), scale);
            commands.tint(color).alpha((float) alpha);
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
