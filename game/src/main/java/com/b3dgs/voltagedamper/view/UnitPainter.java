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
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.roster.UnitKind;
import com.b3dgs.voltagedamper.world.Fight;
import com.b3dgs.voltagedamper.world.Target;
import com.b3dgs.voltagedamper.world.Unit;
import com.b3dgs.voltagedamper.world.World;

/**
 * Draws the units, their fights and what the player points at: the paths of the selected units, the charge of a unit
 * out of the field, the refused order and the cursor of the gamepad.
 */
final class UnitPainter
{
    /** Color of what obeys. */
    private static final int OBEYS = 0xFF60F0FF;
    /** Color of what is out of the field. */
    private static final int OUT = 0xFFFFB030;
    /** Color of what is off: a dormant unit, a refused order. */
    private static final int OFF = 0xFFFF4030;
    /** Color of the cursor. */
    private static final int CURSOR = 0xFFFFFFFF;
    /** Color behind the gauge of a charge. */
    private static final int BACK = 0xC0101418;
    /** What the picture of a dormant unit is multiplied by. */
    private static final int DORMANT = 0xFF8C8C98;
    /** Width of the lines, in pixels of the pictures. */
    private static final float LINE = 5.0F;
    /** Radius of the ring of the selected unit, in cells. */
    private static final double RING = 0.8;
    /** Radius of the mark of the end of a path, in cells. */
    private static final double GOAL = 0.35;
    /** Half of the width of the gauge of a charge, in cells. */
    private static final double GAUGE = 0.6;
    /** Height of the gauge of a charge, in cells. */
    private static final double GAUGE_HEIGHT = 0.16;
    /** What the gauge of an empty charge still shows, as a share of its width. */
    private static final double GAUGE_LEFT = 0.08;
    /** The picture of the disc under a unit, white to take the color of its player. */
    private static final String DISC = "side-disc";
    /** The picture of a ring, white, of the radius {@link #RING}. */
    private static final String CIRCLE = "ring";
    /** Distance from a unit down to the gauge of its life, in cells. */
    private static final double LIFE_DOWN = 0.85;
    /** Distance from a unit to its gauge, in cells. */
    private static final double GAUGE_UP = 1.05;
    /** Half of the size of the cross of a refused order, in cells. */
    private static final double CROSS = 0.5;
    /** Radius of the cursor, in cells. */
    private static final double CURSOR_RADIUS = 0.6;
    /** End of the ticks of the cursor from its center, in cells. */
    private static final double CURSOR_TICK = 1.0;

    /** The match. */
    private final World world;
    /** The textures. */
    private final BoardTextures textures;
    /** The shapes. */
    private final Shapes shapes;
    /** The painter of the fights. */
    private final EffectPainter effects;
    /** The picture of each kind of unit. */
    private final PartPicture[] pictures;
    /** The picture of the disc under a unit. */
    private final PartPicture discPicture;
    /** The picture of a ring. */
    private final PartPicture ringPicture;

    /**
     * Create the painter.
     * 
     * @param world The match.
     * @param textures The textures.
     * @param shapes The shapes, closed by their owner.
     * @throws com.b3dgs.lionengine.DefinitionException If a unit has no picture.
     */
    UnitPainter(World world, BoardTextures textures, Shapes shapes)
    {
        super();
        this.world = world;
        this.textures = textures;
        effects = new EffectPainter(world, textures);
        this.shapes = shapes;
        discPicture = textures.getPart(DISC);
        ringPicture = textures.getPart(CIRCLE);
        final UnitKind[] kinds = UnitKind.values();
        pictures = new PartPicture[kinds.length];
        for (int i = 0; i < pictures.length; i++)
        {
            pictures[i] = textures.getPart(kinds[i].getPart());
        }
    }

    /**
     * Add the units and the marks to the commands, whose viewport is the one of the view.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param marks What the player points at.
     * @param time The simulated time, in seconds.
     */
    void render(CommandBuffer commands, BoardView view, Marks marks, double time)
    {
        effects.render(commands, view, time);
        shapes.layer(BoardPainter.LAYER_MARKS).blend(BlendMode.NORMAL).width(LINE);
        final Selection selection = marks.getSelection();
        for (int i = 0; i < selection.size(); i++)
        {
            renderSelected(commands, view, world.getUnit(selection.get(i)), selection.size() == 1);
        }
        for (int i = 0; i < world.getUnitCount(); i++)
        {
            final Unit unit = world.getUnit(i);
            if (!unit.isLost())
            {
                renderUnit(commands, view, unit, pictures[unit.getKind().ordinal()]);
                renderLife(commands, view, unit);
            }
        }
        if (marks.getRefusal() > 0.0)
        {
            final double size = CROSS * marks.getRefusal();
            final double x = marks.getRefusedX();
            final double y = marks.getRefusedY();
            shapes.color(OFF);
            line(commands, view, x - size, y - size, x + size, y + size);
            line(commands, view, x - size, y + size, x + size, y - size);
        }
        if (marks.isCursorShown())
        {
            final double x = marks.getCursorX();
            final double y = marks.getCursorY();
            shapes.color(CURSOR);
            circle(commands, view, x, y, CURSOR_RADIUS);
            line(commands, view, x - CURSOR_TICK, y, x - CURSOR_RADIUS, y);
            line(commands, view, x + CURSOR_RADIUS, y, x + CURSOR_TICK, y);
            line(commands, view, x, y - CURSOR_TICK, x, y - CURSOR_RADIUS);
            line(commands, view, x, y + CURSOR_RADIUS, x, y + CURSOR_TICK);
        }
    }

    /**
     * Add the ring of a selected unit and where it goes, with its way there when it is the only one.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param unit The unit.
     * @param alone <code>true</code> if no other one is selected.
     */
    private void renderSelected(CommandBuffer commands, BoardView view, Unit unit, boolean alone)
    {
        shapes.color(getColor(unit));
        circle(commands, view, unit.getX(), unit.getY(), RING);
        final Fight fight = unit.getFight();
        if (fight != null && fight.isOrdered() && world.isStanding(fight.getTarget(), Side.OPPONENT))
        {
            renderTarget(commands, view, fight.getTarget());
        }
        else if (unit.isMoving())
        {
            final int last = unit.getPathLength() - 1;
            final double goalX = unit.getPathX(last);
            final double goalY = unit.getPathY(last);
            shapes.color(world.getColony(Side.PLAYER).getGrid().isInField(goalX, goalY) ? OBEYS : OUT);
            circle(commands, view, goalX, goalY, GOAL);
            if (alone)
            {
                renderPath(commands, view, unit);
            }
        }
    }

    /**
     * Add what is left of the path of a unit.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param unit The unit.
     */
    private void renderPath(CommandBuffer commands, BoardView view, Unit unit)
    {
        double x = unit.getX();
        double y = unit.getY();
        for (int i = unit.getPathNext(); i < unit.getPathLength(); i++)
        {
            line(commands, view, x, y, unit.getPathX(i), unit.getPathY(i));
            x = unit.getPathX(i);
            y = unit.getPathY(i);
        }
    }

    /**
     * Add the mark of the enemy a unit is ordered to go for.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param target The enemy.
     */
    private void renderTarget(CommandBuffer commands, BoardView view, int target)
    {
        final boolean isUnit = Target.isUnit(target);
        final Unit enemy = isUnit ? world.getUnit(Target.getUnit(target)) : null;
        final Footprint footprint = isUnit ? null : world.getLayout().getFootprint(target);
        final double x = isUnit ? enemy.getX() : footprint.getCenterX();
        final double y = isUnit ? enemy.getY() : footprint.getCenterY();
        final double radius = isUnit ? RING : Math.max(footprint.width(), footprint.height()) / 2.0;
        shapes.color(OFF);
        circle(commands, view, x, y, radius);
        line(commands, view, x - radius - GOAL, y, x - radius + GOAL, y);
        line(commands, view, x + radius - GOAL, y, x + radius + GOAL, y);
        line(commands, view, x, y - radius - GOAL, x, y - radius + GOAL);
        line(commands, view, x, y + radius - GOAL, x, y + radius + GOAL);
    }

    /**
     * Add the gauge of the life of a unit under it, once it is hurt.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param unit The unit.
     */
    private void renderLife(CommandBuffer commands, BoardView view, Unit unit)
    {
        if (unit.getLife() < 1.0)
        {
            final double left = unit.getX() - GAUGE;
            final double top = unit.getY() - LIFE_DOWN;
            shapes.color(BACK);
            bar(commands, view, left, top, 2.0 * GAUGE);
            shapes.color(LampPainter.LIFE);
            bar(commands, view, left, top, 2.0 * GAUGE * unit.getLife());
        }
    }

    /**
     * Add a unit over a disc in the color of its player, and the gauge of its charge while it is not full.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param unit The unit.
     * @param picture Its picture.
     */
    private void renderUnit(CommandBuffer commands, BoardView view, Unit unit, PartPicture picture)
    {
        stamp(commands, view, discPicture, unit.getX(), unit.getY(), 1.0);
        commands.tint(SideColors.get(unit.getSide())).layer(BoardPainter.LAYER_FIELD);
        commands.add(textures.getSheet(), picture.x(), picture.y(), picture.width(), picture.height())
                .pivot((float) (picture.width() / 2.0), (float) (picture.height() / 2.0))
                .position(view.toViewX(unit.getX()), view.toViewY(unit.getY()))
                .rotation((float) Math.toDegrees(Math.atan2(unit.getFacingY(), unit.getFacingX())))
                .normalMap(textures.getSheetRelief())
                .layer(BoardPainter.LAYER_UNITS);
        if (unit.isDormant())
        {
            commands.tint(DORMANT);
        }
        if (unit.getCharge() < 1.0 && unit.getSide() == Side.PLAYER)
        {
            final double left = unit.getX() - GAUGE;
            final double top = unit.getY() + GAUGE_UP;
            shapes.color(BACK);
            bar(commands, view, left, top, 2.0 * GAUGE);
            shapes.color(getColor(unit));
            bar(commands, view, left, top, 2.0 * GAUGE * Math.max(GAUGE_LEFT, unit.getCharge()));
        }
    }

    /**
     * Get the color that tells whether a unit obeys.
     * 
     * @param unit The unit.
     * @return The color.
     */
    private static int getColor(Unit unit)
    {
        final int color;
        if (unit.isControlled())
        {
            color = OBEYS;
        }
        else if (unit.isDormant())
        {
            color = OFF;
        }
        else
        {
            color = OUT;
        }
        return color;
    }

    /**
     * Add a bar of a gauge.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param left Its left, in cells.
     * @param top Its top, in cells.
     * @param width Its width, in cells.
     */
    private void bar(CommandBuffer commands, BoardView view, double left, double top, double width)
    {
        shapes.fillRectangle(commands,
                             view.toViewX(left),
                             view.toViewY(top),
                             (float) (width * BoardView.ART),
                             (float) (GAUGE_HEIGHT * BoardView.ART));
    }

    /**
     * Add a line.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param x1 Its start, horizontally, in cells.
     * @param y1 Its start, vertically, in cells.
     * @param x2 Its end, horizontally, in cells.
     * @param y2 Its end, vertically, in cells.
     */
    private void line(CommandBuffer commands, BoardView view, double x1, double y1, double x2, double y2)
    {
        shapes.line(commands, view.toViewX(x1), view.toViewY(y1), view.toViewX(x2), view.toViewY(y2));
    }

    /**
     * Add a ring, in the color of the shapes.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param x Its center, horizontally, in cells.
     * @param y Its center, vertically, in cells.
     * @param radius Its radius, in cells.
     */
    private void circle(CommandBuffer commands, BoardView view, double x, double y, double radius)
    {
        stamp(commands, view, ringPicture, x, y, radius / RING);
        commands.tint(shapes.getColor()).layer(BoardPainter.LAYER_MARKS);
    }

    /**
     * Add a white picture of the sheet.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param picture The picture.
     * @param x Its center, horizontally, in cells.
     * @param y Its center, vertically, in cells.
     * @param size What its size is multiplied by.
     */
    private void stamp(CommandBuffer commands, BoardView view, PartPicture picture, double x, double y, double size)
    {
        commands.add(textures.getSheet(), picture.x(), picture.y(), picture.width(), picture.height())
                .pivot((float) (picture.width() / 2.0), (float) (picture.height() / 2.0))
                .position(view.toViewX(x), view.toViewY(y))
                .scale((float) size, (float) size);
    }
}
