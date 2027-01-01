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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.voltagedamper.Game;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.BoardLoader;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.view.BoardView;
import com.b3dgs.voltagedamper.view.Hud;
import com.b3dgs.voltagedamper.view.Theme;
import com.b3dgs.voltagedamper.view.Marks;
import com.b3dgs.voltagedamper.world.Unit;
import com.b3dgs.voltagedamper.world.World;

/**
 * Test {@link Commander}: the orders of each device.
 */
final class CommanderTest
{
    /** The theme of the tests, the default one of the game. */
    private static final Theme THEME = new Theme("green", 0x0D5238, 0x1B1F26, 0x747C88, 0xFFF4E0, 0xFFB040, 0x50E0FF,
                                                 0xD6AC4A);
    /** Precision of a place. */
    private static final double PRECISION = 1.0E-6;
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / Game.RATE;
    /** A relay of the board of the game, horizontally, in cells. */
    private static final double RELAY_X = 29.0;
    /** A relay of the board of the game, vertically, in cells. */
    private static final double RELAY_Y = 21.5;

    /** The game resources. */
    private final Resources resources = Game.createResources();
    /** The board of the game. */
    private final Board board = BoardLoader.load(resources, "radio");
    /** The match. */
    private final World world = new World(board);
    /** The first unit. */
    private final Unit unit = world.getUnit(0);
    /** The view, on a frame of 1280 by 720. */
    private final BoardView view = new BoardView(board.width(), board.height());
    /** The interface, which needs no picture to place its map. */
    private final Hud hud = new Hud(board, world, null, null, THEME, THEME);
    /** The controls of the view. */
    private final Controls controls = new Controls(resources);
    /** The state of the actions. */
    private final InputState input = controls.getInput();
    /** The orders. */
    private final Commander commander = new Commander(input, world);
    /** What the player points at. */
    private final Marks marks = commander.getMarks();

    /**
     * Create the test.
     */
    CommanderTest()
    {
        super();
        view.resize(1280, 720);
        hud.resize(720);
    }

    /**
     * Play steps, the state advanced before each one as the launcher does. The match waits.
     * 
     * @param count The number of steps.
     */
    private void step(int count)
    {
        for (int i = 0; i < count; i++)
        {
            input.advance();
            controls.update(view, hud, STEP);
            commander.update(view, hud, STEP);
        }
    }

    /**
     * Get the place of a cell on the frame, horizontally.
     * 
     * @param x The cell.
     * @return The place in pixels.
     */
    private double frameX(double x)
    {
        return view.getFrameWidth() / 2.0 + (x - view.getCenterX()) * view.getPixelsPerCell();
    }

    /**
     * Get the place of a cell on the frame, vertically.
     * 
     * @param y The cell.
     * @return The place in pixels.
     */
    private double frameY(double y)
    {
        return view.getFrameHeight() / 2.0 - (y - view.getCenterY()) * view.getPixelsPerCell();
    }

    /**
     * Click with a button of the mouse on a cell.
     * 
     * @param button The button.
     * @param x The cell, horizontally.
     * @param y The cell, vertically.
     */
    private void click(int button, double x, double y)
    {
        input.setPointer(0, frameX(x), frameY(y), true);
        input.press(button);
        step(1);
        input.release(button);
        step(1);
    }

    /**
     * Tap a cell with a finger, which leaves the frame once lifted and is the left button too.
     * 
     * @param x The cell, horizontally.
     * @param y The cell, vertically.
     */
    private void tap(double x, double y)
    {
        input.setPointer(0, frameX(x), frameY(y), true, true);
        input.press(PointerButton.LEFT);
        step(3);
        input.setPointer(0, frameX(x), frameY(y), false, false);
        input.release(PointerButton.LEFT);
        step(1);
    }

    /**
     * Press a button of the gamepad.
     * 
     * @param button The button.
     */
    private void press(int button)
    {
        input.press(button);
        step(1);
        input.release(button);
        step(1);
    }

    /**
     * Check if the relay is switched off.
     * 
     * @return <code>true</code> if it is.
     */
    private boolean isRelayOff()
    {
        final PowerGrid grid = world.getGrid();
        return grid.isOff(grid.findRelay(RELAY_X, RELAY_Y, 0.0));
    }

    /**
     * Test the mouse: the left button selects a unit, switches a relay and selects nothing on the bare board, the
     * right one orders.
     */
    @Test
    void testMouse()
    {
        click(PointerButton.RIGHT, 19.5, 24.5);

        assertFalse(unit.isMoving());

        click(PointerButton.LEFT, unit.getX() + 0.4, unit.getY());

        assertEquals(0, marks.getSelected());

        click(PointerButton.RIGHT, 19.5, 24.5);

        assertTrue(unit.isMoving());
        assertEquals(19.5, unit.getPathX(unit.getPathLength() - 1), PRECISION);
        assertEquals(24.5, unit.getPathY(unit.getPathLength() - 1), PRECISION);
        assertEquals(0.0, marks.getRefusal(), PRECISION);

        click(PointerButton.LEFT, RELAY_X, RELAY_Y);

        assertTrue(isRelayOff());
        assertEquals(0, marks.getSelected());

        click(PointerButton.LEFT, RELAY_X, RELAY_Y);

        assertFalse(isRelayOff());

        click(PointerButton.LEFT, 25.0, 23.0);

        assertEquals(World.NONE, marks.getSelected());
    }

    /**
     * Test that a drag selects nothing, and that the map takes an order but no selection.
     */
    @Test
    void testDragAndMap()
    {
        input.setPointer(0, frameX(unit.getX()), frameY(unit.getY()), true);
        input.press(PointerButton.LEFT);
        step(1);
        input.setPointer(0, frameX(unit.getX()) + 50.0, frameY(unit.getY()), true);
        step(1);
        input.release(PointerButton.LEFT);
        step(1);

        assertEquals(World.NONE, marks.getSelected());

        marks.select(0);
        input.setPointer(0, 19.0 + 30.5 * 4.0, 573.0 + 20.5 * 4.0, true);
        input.press(PointerButton.LEFT);
        step(1);
        input.release(PointerButton.LEFT);
        step(1);

        assertEquals(0, marks.getSelected());
        assertFalse(unit.isMoving());

        input.press(PointerButton.RIGHT);
        step(1);

        assertEquals(30.5, unit.getPathX(unit.getPathLength() - 1), PRECISION);
        assertEquals(11.5, unit.getPathY(unit.getPathLength() - 1), PRECISION);
    }

    /**
     * Test the touch screen: a tap selects a unit, a tap of the bare board orders it, a tap of a relay switches it.
     */
    @Test
    void testTouch()
    {
        tap(19.5, 24.5);

        assertFalse(unit.isMoving());

        tap(unit.getX() + 1.2, unit.getY());

        assertEquals(0, marks.getSelected());

        tap(19.5, 24.5);

        assertEquals(0, marks.getSelected());
        assertTrue(unit.isMoving());
        assertEquals(19.5, unit.getPathX(unit.getPathLength() - 1), PRECISION);

        tap(RELAY_X + 1.3, RELAY_Y);

        assertTrue(isRelayOff());
    }

    /**
     * Test the gamepad: its cursor appears at the center, moves with the stick, goes to a unit next to it and
     * follows it, its buttons select and order, and the mouse hides it.
     */
    @Test
    void testGamepad()
    {
        assertFalse(marks.isCursorShown());

        press(GamepadButton.A);

        assertTrue(marks.isCursorShown());
        assertEquals(24.0, marks.getCursorX(), PRECISION);
        assertEquals(16.0, marks.getCursorY(), PRECISION);

        marks.showCursor(unit.getX() + 1.0, unit.getY() + 0.5);
        step(Game.RATE);

        assertEquals(unit.getX(), marks.getCursorX(), 0.01);
        assertEquals(unit.getY(), marks.getCursorY(), 0.01);

        press(GamepadButton.A);

        assertEquals(0, marks.getSelected());

        input.setAxis(GamepadAxis.LEFT_Y, -1.0);
        step(Game.RATE / 4);
        input.setAxis(GamepadAxis.LEFT_Y, 0.0);
        step(1);

        assertEquals(unit.getY() + Commander.CURSOR_SPEED / 4.0, marks.getCursorY(), 0.1);

        press(GamepadButton.X);

        assertTrue(unit.isMoving());

        press(GamepadButton.A);

        assertEquals(World.NONE, marks.getSelected());

        marks.showCursor(RELAY_X + 1.2, RELAY_Y);
        step(Game.RATE);

        assertEquals(RELAY_X, marks.getCursorX(), 0.01);

        press(GamepadButton.A);

        assertTrue(isRelayOff());

        input.setPointer(0, 100.0, 100.0, true);
        step(1);

        assertFalse(marks.isCursorShown());
    }

    /**
     * Test that the view follows the cursor pushed to an edge, and keeps it when the other stick moves the view.
     */
    @Test
    void testCursorAndView()
    {
        press(GamepadButton.A);
        input.setAxis(GamepadAxis.LEFT_X, 1.0);
        step(3 * Game.RATE);

        assertTrue(view.getCenterX() > 24.0);
        assertTrue(marks.getCursorX() > view.getCenterX());
        assertTrue(marks.getCursorX() <= view.getCenterX() + view.getCellsWide() / 2.0 + PRECISION);

        input.setAxis(GamepadAxis.LEFT_X, 0.0);
        input.setAxis(GamepadAxis.RIGHT_X, -1.0);
        step(3 * Game.RATE);

        assertTrue(marks.getCursorX() <= view.getCenterX() + view.getCellsWide() / 2.0 + PRECISION);
    }

    /**
     * Test that the order to a unit out of the field is refused, which shows for a while.
     */
    @Test
    void testRefused()
    {
        assertTrue(world.order(0, 14.5, 29.5));
        for (int i = 0; i < 5 * Game.RATE; i++)
        {
            world.update(STEP);
        }
        assertFalse(unit.isControlled());

        click(PointerButton.LEFT, unit.getX(), unit.getY());

        assertEquals(0, marks.getSelected());

        click(PointerButton.RIGHT, 18.5, 20.5);

        assertFalse(unit.isMoving());
        assertTrue(marks.getRefusal() > 0.0);
        assertEquals(18.5, marks.getRefusedX(), 0.05);
        assertEquals(20.5, marks.getRefusedY(), 0.05);

        step(Game.RATE);

        assertEquals(0.0, marks.getRefusal(), PRECISION);
    }

    /**
     * Test that a tap on the button of the themes is no order for the selected unit.
     */
    @Test
    void testThemeButton()
    {
        tap(unit.getX() + 0.2, unit.getY());

        assertEquals(0, marks.getSelected());

        input.setPointer(0, 286.0, 684.0, true, true);
        input.press(PointerButton.LEFT);
        step(3);
        input.setPointer(0, 286.0, 684.0, false, false);
        input.release(PointerButton.LEFT);
        step(1);

        assertFalse(unit.isMoving());
        assertEquals(0, marks.getSelected());

        tap(view.toCellX(386.0), view.toCellY(684.0));

        assertTrue(unit.isMoving());
    }
}
