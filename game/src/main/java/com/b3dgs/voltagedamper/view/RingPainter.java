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
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.Boost;
import com.b3dgs.voltagedamper.roster.Buildable;
import com.b3dgs.voltagedamper.roster.Catalog;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.strings.Strings;
import com.b3dgs.voltagedamper.world.Colony;
import com.b3dgs.voltagedamper.world.Workshop;
import com.b3dgs.voltagedamper.world.World;

/**
 * Draws the ring of what can be ordered: the picture, the name and the cost of each choice, what the current one is for
 * with the circle of its reach, and how many units the Microprocessor has to make.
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
    /** Color of the circle of a reach. */
    private static final int REACH = 0xB0FFFFFF;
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
    /** The widest name, in reference pixels: its letters get smaller beyond. */
    private static final double NAME_WIDTH = 122.0;
    /** Height of the letters of what a choice is for, in reference pixels. */
    private static final double ROLE = 10.0;
    /** Distance from the choices down to what the current one is for, in reference pixels. */
    private static final double ROLE_DOWN = 34.0;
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
    /** What they are for. */
    private final Map<Buildable, String> roles = new HashMap<>();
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
        for (final Buildable kind : Catalog.getAll())
        {
            names.put(kind, strings.get(Strings.getPartKey(kind.getPart())));
            roles.put(kind, strings.get(Strings.getRoleKey(kind.getPart())));
        }
    }

    /**
     * Add the ring to the commands, which have no viewport, if it is open.
     * 
     * @param commands The commands of the frame.
     * @param view The view, for the scale of the board.
     * @param ring The ring.
     */
    void render(CommandBuffer commands, BoardView view, Ring ring)
    {
        if (ring.isOpen())
        {
            final double unit = ring.getUnit();
            shapes.layer(Hud.LAYER).blend(BlendMode.NORMAL);
            renderReach(commands, view, ring);
            for (int i = 0; i < ring.size(); i++)
            {
                final float x = (float) ring.getX(i);
                final float y = (float) ring.getY(i);
                final float radius = (float) (Ring.DISC * unit);
                shapes.color(PANEL).fillCircle(commands, x, y, radius);
                shapes.color(i == ring.getCurrent() ? CURRENT : accent)
                      .width((float) (LINE * unit))
                      .circle(commands, x, y, radius);
                renderChoice(commands, ring.getChoice(i), isOrdered(ring, i), x, y, unit);
            }
            renderRole(commands, view, ring);
            final Workshop workshop = player.getWorkshop(ring.getFootprint());
            if (workshop != null && workshop.getCount() > 0)
            {
                final double top = ring.getCenterY() - COUNT * unit / 2.0;
                writeNumber(commands, workshop.getCount(), COUNT_DIGITS, ring.getCenterX(), top, COUNT, unit, lit);
            }
        }
    }

    /**
     * Check if the player can order a choice now.
     * 
     * @param ring The ring.
     * @param choice The rank of the choice.
     * @return <code>true</code> if its copper is there, and for the overclock if there is something to make faster.
     */
    private boolean isOrdered(Ring ring, int choice)
    {
        final boolean ordered;
        if (ring.getChoice(choice) == Boost.OVERCLOCK)
        {
            final Workshop workshop = player.getWorkshop(ring.getFootprint());
            ordered = workshop != null
                      && workshop.getCount() > 0
                      && player.getOverclock().isReady(ring.getFootprint());
        }
        else
        {
            ordered = player.getCopper() >= ring.getChoice(choice).getCost();
        }
        return ordered;
    }

    /**
     * Add the circle of the reach of the current choice, around the footprint.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param ring The ring.
     */
    private void renderReach(CommandBuffer commands, BoardView view, Ring ring)
    {
        if (ring.getChoice(ring.getCurrent()) instanceof final ComponentKind kind && kind.getReach() > 0.0)
        {
            final PowerGrid grid = player.getGrid();
            final double scale = view.getPixelsPerCell();
            final int footprint = ring.getFootprint();
            final double x = view.getFrameWidth() / 2.0 + (grid.getX(footprint) - view.getCenterX()) * scale;
            final double y = view.getFrameHeight() / 2.0 + (view.getCenterY() - grid.getY(footprint)) * scale;
            shapes.color(REACH)
                  .width((float) (LINE * ring.getUnit()))
                  .circle(commands, (float) x, (float) y, (float) (kind.getReach() * scale));
        }
    }

    /**
     * Write what the current choice is for, under the ring and inside the frame.
     * 
     * @param commands The commands of the frame.
     * @param view The view, for the size of the frame.
     * @param ring The ring.
     */
    private void renderRole(CommandBuffer commands, BoardView view, Ring ring)
    {
        final double unit = ring.getUnit();
        final String role = roles.get(ring.getChoice(ring.getCurrent()));
        final double around = font.getWidth(role, ROLE * unit) / 2.0 + 2.0 * NAME_AROUND * unit;
        final double right = Math.min(view.getFrameWidth() - around, ring.getCenterX());
        final double x = Math.max(around, right);
        writeText(commands, role, x, ring.getCenterY() + (ring.getRadius() + Ring.DISC + ROLE_DOWN) * unit, ROLE, unit);
    }

    /**
     * Add what a choice is.
     * 
     * @param commands The commands of the frame.
     * @param choice The choice.
     * @param ordered <code>true</code> if the player can order it now.
     * @param x Its center on the frame, horizontally, in pixels.
     * @param y Its center on the frame, vertically, in pixels.
     * @param unit Pixels of the frame per reference pixel.
     */
    private void renderChoice(CommandBuffer commands,
                              Buildable choice,
                              boolean ordered,
                              double x,
                              double y,
                              double unit)
    {
        final PartPicture picture = textures.getPart(choice.getPart());
        final float scale = (float) (PICTURE * unit / Math.max(picture.width(), picture.height()));
        commands.add(textures.getSheet(), picture.x(), picture.y(), picture.width(), picture.height())
                .pivot((float) (picture.width() / 2.0), (float) (picture.height() / 2.0))
                .position((float) x, (float) (y - PICTURE_UP * unit))
                .scale(scale, scale)
                .layer(Hud.LAYER);
        if (!ordered)
        {
            commands.tint(DARK);
        }
        if (choice.getCost() > 0)
        {
            final int color = ordered ? lit : Display.ALERT;
            writeNumber(commands, choice.getCost(), COST_DIGITS, x, y + COST_DOWN * unit, COST, unit, color);
        }
        final String name = names.get(choice);
        final double letters = Math.min(LETTERS, LETTERS * NAME_WIDTH / font.getWidth(name, LETTERS));
        writeText(commands, name, x, y + (Ring.DISC + NAME_DOWN) * unit, letters, unit);
    }

    /**
     * Write a text on a dark strip.
     * 
     * @param commands The commands of the frame.
     * @param text The text.
     * @param x Its center, in pixels.
     * @param top The top of its letters, in pixels.
     * @param letters The height of its letters, in reference pixels.
     * @param unit Pixels of the frame per reference pixel.
     */
    private void writeText(CommandBuffer commands, String text, double x, double top, double letters, double unit)
    {
        final double size = letters * unit;
        final double around = NAME_AROUND * unit;
        final double width = font.getWidth(text, size);
        shapes.color(BACK)
              .fillRectangle(commands,
                             (float) (x - width / 2.0 - around),
                             (float) (top - around),
                             (float) (width + 2.0 * around),
                             (float) (size + 2.0 * around));
        shapes.color(NAME);
        font.draw(commands, shapes, text, x - width / 2.0, top, size);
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
