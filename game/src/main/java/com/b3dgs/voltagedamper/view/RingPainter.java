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

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.roster.Buildable;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;
import com.b3dgs.voltagedamper.strings.Strings;
import com.b3dgs.voltagedamper.world.Colony;
import com.b3dgs.voltagedamper.world.Workshop;
import com.b3dgs.voltagedamper.world.World;

/**
 * Draws the ring of what can be ordered: the picture, the name and the cost of each choice, and how many units the
 * Microprocessor has to make.
 */
final class RingPainter
{
    /** Color behind a choice. */
    private static final int PANEL = 0xF0303C48;
    /** Color behind a name. */
    private static final int BACK = 0xE0101418;
    /** Color of the border of the current choice. */
    private static final int CURRENT = 0xFFFFFFFF;
    /** Color of a name. */
    private static final int NAME = 0xFFE4E9E2;
    /** What a picture out of the copper of the player is multiplied by. */
    private static final int DARK = 0xFF606068;
    /** Width of the lines, in reference pixels. */
    private static final double LINE = 2.0;
    /** Side of a picture, in reference pixels. */
    private static final double PICTURE = 44.0;
    /** Distance from the center of a choice up to the one of its picture, in reference pixels. */
    private static final double PICTURE_UP = 8.0;
    /** Height of the digits of a cost, in reference pixels. */
    private static final double COST = 13.0;
    /** Digits of a cost. */
    private static final int COST_DIGITS = 3;
    /** Digits of the number of units to make. */
    private static final int COUNT_DIGITS = 1;
    /** Space around a number in its window, in reference pixels. */
    private static final double NUMBER_AROUND = 3.0;
    /** Distance from the center of a choice down to its cost, in reference pixels. */
    private static final double COST_DOWN = 16.0;
    /** Height of the letters of a name, in reference pixels. */
    private static final double LETTERS = 9.0;
    /** Distance from a choice down to its name, in reference pixels. */
    private static final double NAME_DOWN = 9.0;
    /** Space around a name, in reference pixels. */
    private static final double NAME_AROUND = 4.0;
    /** Height of the digits of the number of units to make, in reference pixels. */
    private static final double COUNT = 22.0;

    /** What the player has. */
    private final Colony player;
    /** The textures. */
    private final BoardTextures textures;
    /** The shapes. */
    private final Shapes shapes;
    /** The font. */
    private final StrokeFont font;
    /** The names of what can be ordered. */
    private final Map<Buildable, String> names = new HashMap<>();
    /** The painter of the numbers. */
    private final Display display;
    /** The color of the borders. */
    private final int accent;
    /** The color of the lit segments. */
    private final int lit;

    /**
     * Create the painter.
     * 
     * @param world The match.
     * @param textures The textures, with the shapes and the font.
     * @param strings The texts.
     * @param theme The theme of the colors.
     */
    RingPainter(World world, BoardTextures textures, StringTable strings, Theme theme)
    {
        super();
        player = world.getColony(Side.PLAYER);
        this.textures = textures;
        font = textures.getFont();
        shapes = textures.getShapes();
        display = new Display(textures, textures.getShapes(), Hud.LAYER);
        accent = Theme.opaque(theme.accent());
        lit = Theme.opaque(theme.display());
        for (final Buildable kind : ComponentKind.values())
        {
            names.put(kind, strings.get(Strings.getPartKey(kind.getPart())));
        }
        for (final Buildable kind : UnitKind.values())
        {
            names.put(kind, strings.get(Strings.getPartKey(kind.getPart())));
        }
    }

    /**
     * Add the ring to the commands, which have no viewport, if it is open.
     * 
     * @param commands The commands of the frame.
     * @param ring The ring.
     */
    void render(CommandBuffer commands, Ring ring)
    {
        if (ring.isOpen())
        {
            final double unit = ring.getUnit();
            shapes.layer(Hud.LAYER).blend(BlendMode.NORMAL);
            for (int i = 0; i < ring.size(); i++)
            {
                final float x = (float) ring.getX(i);
                final float y = (float) ring.getY(i);
                final float radius = (float) (Ring.DISC * unit);
                shapes.color(PANEL).fillCircle(commands, x, y, radius);
                shapes.color(i == ring.getCurrent() ? CURRENT : accent)
                      .width((float) (LINE * unit))
                      .circle(commands, x, y, radius);
                renderChoice(commands, ring.getChoice(i), x, y, unit);
            }
            final Workshop workshop = player.getWorkshop(ring.getFootprint());
            if (workshop != null && workshop.getCount() > 0)
            {
                final double top = ring.getCenterY() - COUNT * unit / 2.0;
                writeNumber(commands, workshop.getCount(), COUNT_DIGITS, ring.getCenterX(), top, COUNT, unit, lit);
            }
        }
    }

    /**
     * Add what a choice is.
     * 
     * @param commands The commands of the frame.
     * @param choice The choice.
     * @param x Its center on the frame, horizontally, in pixels.
     * @param y Its center on the frame, vertically, in pixels.
     * @param unit Pixels of the frame per reference pixel.
     */
    private void renderChoice(CommandBuffer commands, Buildable choice, double x, double y, double unit)
    {
        final boolean paid = player.getCopper() >= choice.getCost();
        final PartPicture picture = textures.getPart(choice.getPart());
        final float scale = (float) (PICTURE * unit / Math.max(picture.width(), picture.height()));
        commands.add(textures.getSheet(), picture.x(), picture.y(), picture.width(), picture.height())
                .pivot((float) (picture.width() / 2.0), (float) (picture.height() / 2.0))
                .position((float) x, (float) (y - PICTURE_UP * unit))
                .scale(scale, scale)
                .layer(Hud.LAYER);
        if (!paid)
        {
            commands.tint(DARK);
        }
        final int color = paid ? lit : Display.ALERT;
        writeNumber(commands, choice.getCost(), COST_DIGITS, x, y + COST_DOWN * unit, COST, unit, color);
        final String name = names.get(choice);
        final double width = font.getWidth(name, LETTERS * unit) + 2.0 * NAME_AROUND * unit;
        final double top = y + (Ring.DISC + NAME_DOWN) * unit;
        shapes.color(BACK)
              .fillRectangle(commands,
                             (float) (x - width / 2.0),
                             (float) (top - NAME_AROUND * unit),
                             (float) width,
                             (float) ((LETTERS + 2.0 * NAME_AROUND) * unit));
        shapes.color(NAME);
        final double size = LETTERS * unit;
        font.draw(commands, shapes, name, x - font.getWidth(name, size) / 2.0, top, size);
    }

    /**
     * Write a number in a window of its own.
     * 
     * @param commands The commands of the frame.
     * @param number The number.
     * @param digits The count of its digits.
     * @param x Its center, in pixels.
     * @param y The top of its digits, in pixels.
     * @param height The height of its digits, in reference pixels.
     * @param unit Pixels of the frame per reference pixel.
     * @param color The color of the lit segments.
     */
    private void writeNumber(CommandBuffer commands,
                             int number,
                             int digits,
                             double x,
                             double y,
                             double height,
                             double unit,
                             int color)
    {
        final double size = height * unit;
        final double around = NUMBER_AROUND * unit;
        final double width = Display.getWidth(digits, size);
        final double left = x - width / 2.0;
        display.fill(commands,
                     Display.WINDOW,
                     left - around,
                     y - around,
                     width + 2.0 * around,
                     size + 2.0 * around);
        display.renderNumber(commands, number, digits, 0, left, y, size, color);
    }
}
