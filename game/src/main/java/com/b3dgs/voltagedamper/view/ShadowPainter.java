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
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.power.Layout;
import com.b3dgs.voltagedamper.world.Unit;
import com.b3dgs.voltagedamper.world.World;

/**
 * Draws the shadows the lamp throws, away from it: the farther the lamp and the higher a component, the longer its
 * shadow. What is being soldered has a shadow as strong as the work done.
 */
final class ShadowPainter
{
    /** Number of pictures a shadow is made of, from the foot of a component to its top. */
    private static final int STEPS = 3;
    /** Opacity of each one. */
    private static final double DARK = 0.34;
    /** What the length of a shadow is multiplied by, to see it close to the lamp too. */
    private static final double LONG = 1.8;
    /** Longest shadow, as a share of the height of what throws it. */
    private static final double LONGEST = 1.7;
    /** A quarter turn, in degrees. */
    private static final float QUARTER = 90.0F;
    /** How far out of the view something still throws a shadow in it, in cells. */
    private static final double MARGIN = 4.0;

    /** The match. */
    private final World world;
    /** The textures. */
    private final BoardTextures textures;
    /** The lamp. */
    private final Lamp lamp;

    /**
     * Create the painter.
     * 
     * @param world The match.
     * @param textures The textures.
     * @param lamp The lamp.
     */
    ShadowPainter(World world, BoardTextures textures, Lamp lamp)
    {
        super();
        this.world = world;
        this.textures = textures;
        this.lamp = lamp;
    }

    /**
     * Add the shadows of the components, on the board and under every component.
     * 
     * @param commands The commands of the frame, whose viewport is the one of the view.
     * @param view The view.
     */
    void renderParts(CommandBuffer commands, BoardView view)
    {
        final Layout layout = world.getLayout();
        for (int i = 0; i < layout.size(); i++)
        {
            final Footprint footprint = layout.getFootprint(i);
            final boolean site = world.getSite(i) != null;
            if ((site || !layout.isEmpty(i)) && view.isSeen(footprint.getCenterX(), footprint.getCenterY(), MARGIN))
            {
                final String part = site ? world.getSite(i).getKind().getPart() : layout.getPart(i);
                add(commands,
                    view,
                    textures.getPart(part),
                    footprint.getCenterX(),
                    footprint.getCenterY(),
                    footprint.turned() ? QUARTER : 0.0F,
                    BoardPainter.LAYER_BOARD,
                    site ? world.getSite(i).getProgress() : 1.0);
            }
        }
    }

    /**
     * Add the shadows of the units, over the components and under every unit.
     * 
     * @param commands The commands of the frame, whose viewport is the one of the view.
     * @param view The view.
     */
    void renderUnits(CommandBuffer commands, BoardView view)
    {
        for (int i = 0; i < world.getUnitCount(); i++)
        {
            final Unit unit = world.getUnit(i);
            if (!unit.isLost() && view.isSeen(unit.getX(), unit.getY(), MARGIN))
            {
                add(commands,
                    view,
                    textures.getPart(unit.getKind().getPart()),
                    unit.getX(),
                    unit.getY(),
                    (float) Math.toDegrees(Math.atan2(unit.getFacingY(), unit.getFacingX())),
                    BoardPainter.LAYER_UNITS,
                    1.0);
            }
        }
    }

    /**
     * Add a shadow.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param picture The place of what throws it in its sheet.
     * @param cellX The cell of its center, horizontally.
     * @param cellY The cell of its center, vertically.
     * @param rotation Its rotation, in degrees.
     * @param layer The layer.
     * @param strength The strength of the shadow, from 0 to 1.
     */
    private void add(CommandBuffer commands,
                     BoardView view,
                     PartPicture picture,
                     double cellX,
                     double cellY,
                     float rotation,
                     int layer,
                     double strength)
    {
        final double x = view.toViewX(cellX);
        final double y = view.toViewY(cellY);
        final double awayX = LONG * (x - lamp.getX()) / lamp.getHeight();
        final double awayY = LONG * (y - lamp.getY()) / lamp.getHeight();
        final double away = Math.sqrt(awayX * awayX + awayY * awayY);
        final double reach = picture.rise() * (away > LONGEST ? LONGEST / away : 1.0) / STEPS;
        for (int i = 1; i <= STEPS; i++)
        {
            commands.add(textures.getSheetShadow(), picture.x(), picture.y(), picture.width(), picture.height())
                    .pivot((float) (picture.width() / 2.0), (float) (picture.height() / 2.0))
                    .position((float) (x + awayX * reach * i), (float) (y + awayY * reach * i))
                    .rotation(rotation)
                    .alpha((float) (DARK * strength))
                    .blend(BlendMode.MULTIPLY)
                    .layer(layer);
        }
    }
}
