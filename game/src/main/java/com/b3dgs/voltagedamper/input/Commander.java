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
package com.b3dgs.voltagedamper.input;

import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.TouchGesture;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.view.BoardView;
import com.b3dgs.voltagedamper.view.Hud;
import com.b3dgs.voltagedamper.view.Marks;
import com.b3dgs.voltagedamper.world.World;

/**
 * The orders of the player, from each device. A press of a unit selects it and a press of a relay diode switches it,
 * with the left button, a finger or the cursor of the gamepad. The right button, a finger on the bare board and the
 * button of the gamepad order the selected unit to go there. The cursor of the gamepad keeps the view around it, and
 * goes by itself to the unit or the relay next to it once its stick is released.
 */
public final class Commander
{
    /** Speed of the cursor at the default zoom, in cells per second. */
    public static final double CURSOR_SPEED = 16.0;
    /** How far from a unit the mouse selects it, in cells. */
    private static final double MOUSE_REACH = 0.9;
    /** How far from a unit a finger or the cursor selects it, in cells. */
    private static final double WIDE_REACH = 1.4;
    /** How far around a relay the mouse switches it, in cells. */
    private static final double MOUSE_MARGIN = 0.1;
    /** How far around a relay a finger or the cursor switches it, in cells. */
    private static final double WIDE_MARGIN = 0.5;
    /** Share of the way to what it goes to the cursor does per second, before the limit of one step. */
    private static final double SNAP = 12.0;
    /** How close to an edge of the frame the cursor goes before the view follows it, in cells. */
    private static final double EDGE = 3.0;

    /** The state of the actions. */
    private final InputState input;
    /** The match. */
    private final World world;
    /** What the player points at. */
    private final Marks marks = new Marks();
    /** The tap of a finger, or the click of the mouse. */
    private final TouchGesture gesture = new TouchGesture();
    /** <code>true</code> if the gesture started on the map. */
    private boolean onMap;
    /** The last place of the pointer, horizontally. */
    private double lastX;
    /** The last place of the pointer, vertically. */
    private double lastY;

    /**
     * Create the orders.
     * 
     * @param input The state of the actions.
     * @param world The match.
     */
    public Commander(InputState input, World world)
    {
        super();
        this.input = input;
        this.world = world;
    }

    /**
     * Get what the player points at.
     * 
     * @return The marks.
     */
    public Marks getMarks()
    {
        return marks;
    }

    /**
     * Give the orders of one fixed step.
     * 
     * @param view The view, which follows the cursor of the gamepad.
     * @param hud The interface, whose map takes an order too.
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(BoardView view, Hud hud, double stepSeconds)
    {
        marks.update(stepSeconds);
        point(view, hud, stepSeconds);
        final double stickX = input.getValue(Controls.CURSOR_X);
        final double stickY = input.getValue(Controls.CURSOR_Y);
        final boolean moved = Double.compare(stickX, 0.0) != 0 || Double.compare(stickY, 0.0) != 0;
        final boolean selects = input.wasPressed(Controls.CURSOR_SELECT);
        final boolean orders = input.wasPressed(Controls.CURSOR_ORDER);
        if (!marks.isCursorShown() && (moved || selects || orders))
        {
            marks.showCursor(view.getCenterX(), view.getCenterY());
        }
        else if (marks.isCursorShown())
        {
            final double speed = CURSOR_SPEED * BoardView.DEFAULT_ZOOM / view.getZoom() * stepSeconds;
            moveCursor(view, stickX * speed, stickY * speed, moved, Math.min(1.0, SNAP * stepSeconds));
            if (selects && !press(marks.getCursorX(), marks.getCursorY(), WIDE_REACH, WIDE_MARGIN))
            {
                marks.select(World.NONE);
            }
            if (orders)
            {
                order(marks.getCursorX(), marks.getCursorY());
            }
        }
    }

    /**
     * Give the orders of the mouse or of a finger.
     * 
     * @param view The view.
     * @param hud The interface.
     * @param stepSeconds The duration of the step, in seconds.
     */
    private void point(BoardView view, Hud hud, double stepSeconds)
    {
        final double x = input.getPointerX(0);
        final double y = input.getPointerY(0);
        gesture.update(input, stepSeconds);
        if (Double.compare(x, lastX) != 0 || Double.compare(y, lastY) != 0 || gesture.wasStarted())
        {
            lastX = x;
            lastY = y;
            marks.hideCursor();
        }
        if (gesture.wasStarted())
        {
            onMap = hud.isOnMap(gesture.getStartX(), gesture.getStartY())
                    || hud.isOnThemeButton(gesture.getStartX(), gesture.getStartY());
        }
        if (gesture.wasTapped() && !onMap)
        {
            tap(view.toCellX(gesture.getStartX()), view.toCellY(gesture.getStartY()));
        }
        if (input.wasPressed(Controls.ORDER))
        {
            if (hud.isOnMap(x, y))
            {
                order(hud.toCellX(x), hud.toCellY(y));
            }
            else
            {
                order(view.toCellX(x), view.toCellY(y));
            }
        }
    }

    /**
     * Give the order of a click of the left button, or of a tap of a finger. The finger is known by leaving the frame
     * once lifted: on the bare board it orders the selected unit, where the mouse selects none.
     * 
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     */
    private void tap(double x, double y)
    {
        if (input.isPointerInside(0))
        {
            if (!press(x, y, MOUSE_REACH, MOUSE_MARGIN))
            {
                marks.select(World.NONE);
            }
        }
        else if (!press(x, y, WIDE_REACH, WIDE_MARGIN))
        {
            order(x, y);
        }
    }

    /**
     * Select the unit at a place, or else switch the relay there.
     * 
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @param reach How far a unit is still found, in cells.
     * @param margin How far around it a relay is still found, in cells.
     * @return <code>true</code> if there was one or the other.
     */
    private boolean press(double x, double y, double reach, double margin)
    {
        final int unit = world.findUnit(x, y, reach);
        final int relay = unit == World.NONE ? world.getGrid().findRelay(x, y, margin) : PowerGrid.NONE;
        if (unit != World.NONE)
        {
            marks.select(unit);
        }
        else if (relay != PowerGrid.NONE)
        {
            world.getGrid().toggle(relay);
        }
        return unit != World.NONE || relay != PowerGrid.NONE;
    }

    /**
     * Order the selected unit to go to a place, and show it when it does not obey.
     * 
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     */
    private void order(double x, double y)
    {
        if (marks.getSelected() != World.NONE && !world.order(marks.getSelected(), x, y))
        {
            marks.refuse(x, y);
        }
    }

    /**
     * Move the cursor of the gamepad with its stick, the view following it, or let it go to what is next to it.
     * 
     * @param view The view.
     * @param cellsX The move to the right, in cells.
     * @param cellsY The move up, in cells.
     * @param moved <code>true</code> if the stick is pushed.
     * @param snap Share of the way done to what is next to the cursor.
     */
    private void moveCursor(BoardView view, double cellsX, double cellsY, boolean moved, double snap)
    {
        final double wide = Math.max(0.0, view.getCellsWide() / 2.0 - EDGE);
        final double high = Math.max(0.0, view.getCellsHigh() / 2.0 - EDGE);
        double x = marks.getCursorX() + cellsX;
        double y = marks.getCursorY() + cellsY;
        if (moved)
        {
            view.pan(getExcess(x - view.getCenterX(), wide), getExcess(y - view.getCenterY(), high));
        }
        else
        {
            final int unit = world.findUnit(x, y, WIDE_REACH);
            final PowerGrid grid = world.getGrid();
            final int relay = unit == World.NONE ? grid.findRelay(x, y, WIDE_MARGIN) : PowerGrid.NONE;
            if (unit != World.NONE)
            {
                x += (world.getUnit(unit).getX() - x) * snap;
                y += (world.getUnit(unit).getY() - y) * snap;
            }
            else if (relay != PowerGrid.NONE)
            {
                x += (grid.getX(relay) - x) * snap;
                y += (grid.getY(relay) - y) * snap;
            }
        }
        x -= getExcess(x - view.getCenterX(), view.getCellsWide() / 2.0);
        y -= getExcess(y - view.getCenterY(), view.getCellsHigh() / 2.0);
        marks.showCursor(x, y);
    }

    /**
     * Get how far a distance goes past a limit, on both sides of zero.
     * 
     * @param distance The distance.
     * @param limit The limit, 0 or more.
     * @return What is past it, with the sign of the distance, 0 within the limit.
     */
    private static double getExcess(double distance, double limit)
    {
        double excess = 0.0;
        if (distance > limit)
        {
            excess = distance - limit;
        }
        else if (distance < -limit)
        {
            excess = distance + limit;
        }
        return excess;
    }
}
