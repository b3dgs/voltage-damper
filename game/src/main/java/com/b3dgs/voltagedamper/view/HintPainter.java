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

import java.util.EnumMap;
import java.util.Map;

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.UnitKind;
import com.b3dgs.voltagedamper.strings.Strings;
import com.b3dgs.voltagedamper.world.Colony;
import com.b3dgs.voltagedamper.world.Target;
import com.b3dgs.voltagedamper.world.Unit;
import com.b3dgs.voltagedamper.world.World;

/**
 * Writes what the player must know about the copper of a component, over it: why the last order is refused, why a
 * Smelter waits there, and how to extract until the player has done it once.
 */
final class HintPainter
{
    /** Color behind a text. */
    private static final int BACK = 0xE0101418;
    /** Color of a text. */
    private static final int TEXT = 0xFFFFFFFF;
    /** Height of the letters, in reference pixels. */
    private static final double LETTERS = 12.0;
    /** Space around a text, in reference pixels. */
    private static final double AROUND = 6.0;
    /** Space between a component and its text, in reference pixels. */
    private static final double AWAY = 14.0;
    /** What a unit that waits beside a component takes, in cells. */
    private static final double WAITING = 2.0;
    /** What the counters take on top of the frame, in reference pixels. */
    private static final double TOP = 72.0;

    /** The match. */
    private final World world;
    /** What the player has. */
    private final Colony player;
    /** The shapes. */
    private final Shapes shapes;
    /** The font. */
    private final StrokeFont font;
    /** The texts. */
    private final Map<Hint, String> texts = new EnumMap<>(Hint.class);

    /**
     * Create the painter.
     * 
     * @param world The match.
     * @param textures The textures, with the shapes and the font.
     * @param strings The texts.
     */
    HintPainter(World world, BoardTextures textures, StringTable strings)
    {
        super();
        this.world = world;
        player = world.getColony(Side.PLAYER);
        shapes = textures.getShapes();
        font = textures.getFont();
        for (final Hint hint : Hint.values())
        {
            texts.put(hint, strings.get(Strings.getHintKey(hint.getName())));
        }
    }

    /**
     * Add the hints to the commands, which have no viewport.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param marks What the player points at.
     */
    void render(CommandBuffer commands, BoardView view, Marks marks)
    {
        if (world.getWinner() == null)
        {
            final int first = marks.getHint() == null ? findFirst() : PowerGrid.NONE;
            for (int i = 0; i < player.getGrid().size(); i++)
            {
                final Hint hint = getHint(marks, i, first);
                if (hint != null)
                {
                    write(commands, view, hint, i);
                }
            }
        }
    }

    /**
     * Get what the player must know about a component.
     * 
     * @param marks What the player points at.
     * @param footprint The footprint of the component.
     * @param first The footprint of the first copper to extract, {@link PowerGrid#NONE} for none.
     * @return The hint, <code>null</code> for none.
     */
    private Hint getHint(Marks marks, int footprint, int first)
    {
        Hint hint = null;
        if (marks.getHint() != null && footprint == marks.getHinted())
        {
            hint = marks.getHint();
        }
        else if (isWaitedAt(footprint))
        {
            hint = Hint.FIELD;
        }
        else if (footprint == first)
        {
            hint = Hint.EXTRACT;
        }
        return hint;
    }

    /**
     * Check if a Smelter of the player waits beside a component, out of the field.
     * 
     * @param footprint The footprint of the component.
     * @return <code>true</code> if one does.
     */
    private boolean isWaitedAt(int footprint)
    {
        boolean waited = false;
        for (int i = 0; i < world.getUnitCount() && !waited; i++)
        {
            final Unit unit = world.getUnit(i);
            final boolean there = unit.getTarget() == footprint && !unit.isMoving();
            waited = there && isSmelter(unit) && !unit.isControlled();
        }
        return waited;
    }

    /**
     * Find the copper nearest to the first Smelter of the player, while the player has never extracted any.
     * 
     * @return The footprint, {@link PowerGrid#NONE} without a Smelter that obeys, and once one is sent.
     */
    private int findFirst()
    {
        Unit free = null;
        boolean waits = !player.isMiner();
        for (int i = 0; i < world.getUnitCount() && waits; i++)
        {
            final Unit unit = world.getUnit(i);
            if (isSmelter(unit))
            {
                waits = unit.getTarget() == Target.NONE;
                free = free == null && unit.isControlled() ? unit : free;
            }
        }
        return waits && free != null ? findNearest(free) : PowerGrid.NONE;
    }

    /**
     * Find the copper in the field nearest to a unit.
     * 
     * @param unit The unit.
     * @return The footprint, {@link PowerGrid#NONE} if none.
     */
    private int findNearest(Unit unit)
    {
        final PowerGrid grid = player.getGrid();
        int found = PowerGrid.NONE;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < grid.size(); i++)
        {
            final double dx = grid.getX(i) - unit.getX();
            final double dy = grid.getY(i) - unit.getY();
            final double distance = dx * dx + dy * dy;
            if (distance < best && player.isMinable(i))
            {
                best = distance;
                found = i;
            }
        }
        return found;
    }

    /**
     * Check if a unit is a Smelter of the player.
     * 
     * @param unit The unit.
     * @return <code>true</code> if it is.
     */
    private static boolean isSmelter(Unit unit)
    {
        return unit.getSide() == Side.PLAYER && !unit.isLost() && unit.getKind() == UnitKind.SMELTER;
    }

    /**
     * Write a hint over a component the view shows, or under it where the counters are, inside the frame.
     * 
     * @param commands The commands of the frame.
     * @param view The view.
     * @param hint The hint.
     * @param rank The rank of the footprint of the component.
     */
    private void write(CommandBuffer commands, BoardView view, Hint hint, int rank)
    {
        final Footprint footprint = player.getGrid().getFootprint(rank);
        final double x = footprint.getCenterX();
        final double y = footprint.getCenterY();
        if (view.isSeen(x, y, footprint.width() / 2.0))
        {
            final double unit = Math.max(1, view.getFrameHeight()) / (double) BoardView.REFERENCE_HEIGHT;
            final double scale = view.getPixelsPerCell();
            final String text = texts.get(hint);
            final double size = LETTERS * unit;
            final double around = AROUND * unit;
            final double width = font.getWidth(text, size) + 2.0 * around;
            final double height = size + 2.0 * around;
            final double middleX = view.getFrameWidth() / 2.0 + (x - view.getCenterX()) * scale;
            final double middleY = view.getFrameHeight() / 2.0 + (view.getCenterY() - y) * scale;
            final double away = (footprint.height() / 2.0 + (hint == Hint.FIELD ? WAITING : 0.0)) * scale + AWAY * unit;
            final double over = middleY - away - height;
            final double top = over < TOP * unit ? middleY + away : over;
            final double left = Math.max(0.0, Math.min(view.getFrameWidth() - width, middleX - width / 2.0));
            shapes.layer(Hud.LAYER).blend(BlendMode.NORMAL).color(BACK);
            shapes.fillRectangle(commands, (float) left, (float) top, (float) width, (float) height);
            shapes.color(TEXT);
            font.draw(commands, shapes, text, left + around, top + around, size);
        }
    }
}
