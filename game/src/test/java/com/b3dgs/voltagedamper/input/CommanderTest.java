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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.board.UnitStart;
import com.b3dgs.voltagedamper.Game;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.BoardLoader;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.Placement;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;
import com.b3dgs.voltagedamper.view.BoardView;
import com.b3dgs.voltagedamper.view.Hint;
import com.b3dgs.voltagedamper.view.Hud;
import com.b3dgs.voltagedamper.view.HudButton;
import com.b3dgs.voltagedamper.view.Selection;
import com.b3dgs.voltagedamper.view.Theme;
import com.b3dgs.voltagedamper.view.Marks;
import com.b3dgs.voltagedamper.view.Ring;
import com.b3dgs.voltagedamper.view.Tip;
import com.b3dgs.voltagedamper.world.Colony;
import com.b3dgs.voltagedamper.world.Prospector;
import com.b3dgs.voltagedamper.world.Target;
import com.b3dgs.voltagedamper.world.Unit;
import com.b3dgs.voltagedamper.world.World;

/**
 * Test {@link Commander}: the orders of each device.
 */
final class CommanderTest
{
    /** The theme of the tests, the default one of the game. */
    private static final Theme THEME = new Theme("green", 0x0D5238, 0x1B1F26, 0x747C88, 0xFFF4E0, 0xFFB040, 0x50E0FF,
                                                 0xD6AC4A, 0xFF9A1E);
    /** Precision of a place. */
    private static final double PRECISION = 1.0E-6;
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / Game.RATE;
    /** An empty small footprint of the board of the game in the field, horizontally, in cells. */
    private static final double FREE_X = 20.5;
    /** The same footprint, vertically, in cells. */
    private static final double FREE_Y = 20.0;
    /** An empty large footprint in the field, horizontally, in cells. */
    private static final double LARGE_X = 9.5;
    /** The same footprint, vertically, in cells. */
    private static final double LARGE_Y = 27.5;
    /** A chip with copper, horizontally, in cells. */
    private static final double CHIP_X = 24.0;
    /** The same chip, vertically, in cells. */
    private static final double CHIP_Y = 16.0;
    /** The chip below it, out of the field, vertically, in cells. */
    private static final double FAR_CHIP_Y = 5.0;
    /** The rank of the Smelter. */
    private static final int SMELTER = 2;

    /** The game resources. */
    private final Resources resources = Game.createResources();
    /** The board of the game. */
    private final Board board = BoardLoader.load(resources, "radio");
    /** The match. */
    private final World world = new World(board);
    /** What the player has. */
    private final Colony colony = world.getColony(Side.PLAYER);
    /** The first unit. */
    private final Unit unit = world.getUnit(0);
    /** The view, on a frame of 1280 by 720. */
    private final BoardView view = new BoardView(board.width(), board.height());
    /** The interface, which needs no picture to place its map. */
    private final Hud hud = new Hud(board, world, null, null, THEME);
    /** The controls of the view. */
    private final Controls controls = new Controls(resources);
    /** The state of the actions. */
    private final InputState input = controls.getInput();
    /** The orders. */
    private final Commander commander = new Commander(input, world);
    /** What the player points at. */
    private final Marks marks = commander.getMarks();
    /** What can be ordered on a footprint. */
    private final Ring ring = marks.getRing();

    /**
     * Create the test.
     */
    CommanderTest()
    {
        super();
        view.resize(1280, 720);
        hud.resize(1280, 720);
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
     * Test the mouse: the left button selects a unit, opens the ring of a footprint and selects nothing on the bare
     * board, the right one orders.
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

        click(PointerButton.LEFT, FREE_X, FREE_Y);

        assertTrue(ring.isOpen());
        assertEquals(0, marks.getSelected());

        click(PointerButton.LEFT, 25.0, 23.0);

        assertFalse(ring.isOpen());
        assertEquals(0, marks.getSelected());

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
     * Test the touch screen: a tap selects a unit, a tap of the bare board orders it, a tap of a footprint opens its
     * ring, and one out of the open ring only closes it.
     */
    @Test
    void testTouch()
    {
        tap(24.5, 22.0);

        assertFalse(unit.isMoving());

        tap(unit.getX() + 1.2, unit.getY());

        assertEquals(0, marks.getSelected());

        tap(24.5, 22.0);

        assertEquals(0, marks.getSelected());
        assertTrue(unit.isMoving());
        assertEquals(24.5, unit.getPathX(unit.getPathLength() - 1), PRECISION);

        final double goal = unit.getPathX(unit.getPathLength() - 1);
        tap(FREE_X + 0.9, FREE_Y);

        assertTrue(ring.isOpen());

        tap(25.0, 23.0);

        assertFalse(ring.isOpen());
        assertEquals(goal, unit.getPathX(unit.getPathLength() - 1), PRECISION);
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

        marks.showCursor(FREE_X + 0.9, FREE_Y);
        step(Game.RATE);

        assertEquals(FREE_X, marks.getCursorX(), 0.01);

        press(GamepadButton.A);

        assertTrue(ring.isOpen());

        press(GamepadButton.B);

        assertFalse(ring.isOpen());

        marks.select(0);
        press(GamepadButton.B);

        assertEquals(World.NONE, marks.getSelected());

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
     * Test that a press of a chip sends the Smelter to its copper, with each device and whatever is selected, and that
     * the interface tells why none goes.
     */
    @Test
    void testExtract()
    {
        final int chip = colony.getGrid().find(CHIP_X, CHIP_Y, 0.0);
        click(PointerButton.LEFT, CHIP_X, CHIP_Y);

        assertEquals(SMELTER, marks.getSelected());
        assertEquals(chip, world.getUnit(SMELTER).getTarget());
        assertNull(marks.getHint());
        assertEquals(1, marks.getOrders());

        click(PointerButton.LEFT, CHIP_X, CHIP_Y);

        assertEquals(Hint.SMELTER, marks.getHint());
        assertEquals(1, marks.getOrders());
        assertEquals(chip, marks.getHinted());
        assertEquals(chip, world.getUnit(SMELTER).getTarget());

        step((int) (Marks.HINT_TIME * Game.RATE) + 1);

        assertNull(marks.getHint());

        assertTrue(colony.order(SMELTER, 18.5, 14.5));
        marks.select(0);
        tap(CHIP_X, CHIP_Y);

        assertEquals(chip, world.getUnit(SMELTER).getTarget());
        assertFalse(unit.isMoving());

        assertTrue(colony.order(SMELTER, 18.5, 14.5));
        marks.showCursor(CHIP_X, CHIP_Y);
        press(GamepadButton.A);

        assertEquals(chip, world.getUnit(SMELTER).getTarget());
    }

    /**
     * Test that a press of a chip out of the field sends nothing and tells why.
     */
    @Test
    void testExtractOutOfField()
    {
        final int far = colony.getGrid().find(CHIP_X, FAR_CHIP_Y, 0.0);
        view.center(CHIP_X, FAR_CHIP_Y);
        click(PointerButton.LEFT, CHIP_X, FAR_CHIP_Y);

        assertEquals(Hint.FIELD, marks.getHint());
        assertEquals(far, marks.getHinted());
        assertTrue(marks.getRefusal() > 0.0);
        assertEquals(Target.NONE, world.getUnit(SMELTER).getTarget());
    }

    /**
     * Test that the order to a unit out of the field is refused, which shows for a while.
     */
    @Test
    void testRefused()
    {
        assertTrue(colony.order(0, 14.5, 29.5));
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
     * Test that a tap on the button of the menu is no order for the selected unit.
     */
    @Test
    void testMenuButton()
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

        tap(24.5, 22.0);

        assertTrue(unit.isMoving());
    }

    /**
     * Test that a cancel closes the ring, then selects nothing, then asks for the pause, once.
     */
    @Test
    void testCancelThenPause()
    {
        marks.select(0);
        assertTrue(ring.open(world, colony.getGrid().find(FREE_X, FREE_Y, 0.0)));
        press(Key.ESCAPE);

        assertFalse(ring.isOpen());
        assertEquals(0, marks.getSelected());
        assertFalse(commander.takeLeave());

        press(Key.ESCAPE);

        assertEquals(World.NONE, marks.getSelected());
        assertFalse(commander.takeLeave());

        press(Key.ESCAPE);

        assertTrue(commander.takeLeave());
        assertFalse(commander.takeLeave());
    }

    /**
     * Press a choice of the open ring with the left button of the mouse.
     * 
     * @param choice The rank of the choice.
     */
    private void choose(int choice)
    {
        input.setPointer(0, ring.getX(choice), ring.getY(choice), true);
        input.press(PointerButton.LEFT);
        step(1);
        input.release(PointerButton.LEFT);
        step(1);
    }

    /**
     * Test the building with the mouse: a press of a footprint, then of a choice, sends a Solderer without selecting
     * it.
     */
    @Test
    void testBuildWithMouse()
    {
        final int footprint = colony.getGrid().find(FREE_X, FREE_Y, 0.0);
        click(PointerButton.LEFT, FREE_X, FREE_Y);
        choose(0);

        assertFalse(ring.isOpen());
        assertEquals(ComponentKind.RELAY, world.getSite(footprint).getKind());
        assertEquals(footprint, unit.getTarget());

        click(PointerButton.LEFT, FREE_X, FREE_Y);

        assertFalse(ring.isOpen());

        marks.select(1);
        click(PointerButton.RIGHT, FREE_X, FREE_Y);

        assertEquals(footprint, world.getUnit(1).getTarget());
    }

    /**
     * Test the building with a finger on a choice, and the copper extracted by a tap of the chip.
     */
    @Test
    void testBuildWithFinger()
    {
        final int footprint = colony.getGrid().find(FREE_X, FREE_Y, 0.0);
        tap(FREE_X, FREE_Y);
        tap(view.toCellX(ring.getX(0) + 20.0), view.toCellY(ring.getY(0)));

        assertEquals(ComponentKind.RELAY, world.getSite(footprint).getKind());

        marks.select(SMELTER);
        tap(CHIP_X, CHIP_Y);

        assertEquals(colony.getGrid().find(CHIP_X, CHIP_Y, 0.0), world.getUnit(SMELTER).getTarget());
    }

    /**
     * Test the building with the gamepad: the stick chooses in the open ring without moving the cursor, and a choice
     * out of reach of the copper shows it and keeps the ring.
     */
    @Test
    void testBuildWithGamepad()
    {
        marks.showCursor(FREE_X, FREE_Y);
        press(GamepadButton.A);

        assertEquals(6, ring.size());

        final double x = marks.getCursorX();
        input.setAxis(GamepadAxis.LEFT_X, 1.0);
        step(Game.RATE / 4);

        assertEquals(4, ring.getCurrent());

        input.setAxis(GamepadAxis.LEFT_X, -1.0);
        step(Game.RATE / 4);
        input.setAxis(GamepadAxis.LEFT_X, 0.0);
        step(1);

        assertEquals(1, ring.getCurrent());
        assertEquals(x, marks.getCursorX(), PRECISION);

        press(GamepadButton.B);
        marks.showCursor(LARGE_X, LARGE_Y);
        view.center(LARGE_X, 16.0);
        press(GamepadButton.A);

        assertEquals(ComponentKind.MICROPROCESSOR, ring.getChoice(0));

        press(GamepadButton.A);

        assertTrue(ring.isOpen());
        assertTrue(marks.getShortage() > 0.0);
        assertEquals(0.0, marks.getRefusal(), PRECISION);

        press(GamepadButton.B);
        marks.showCursor(FREE_X, FREE_Y);
        view.center(24.0, 16.0);
        press(GamepadButton.A);
        press(GamepadButton.A);

        assertEquals(ComponentKind.RELAY, world.getSite(colony.getGrid().find(FREE_X, FREE_Y, 0.0)).getKind());
    }

    /**
     * Test that a press of a Microprocessor of the player opens the ring of its units, which stays open to order more.
     */
    @Test
    void testMakeUnits()
    {
        final Footprint place = board.footprints().get(colony.getGrid().find(24.0, 27.0, 0.0));
        final List<Placement> placements = new ArrayList<>(board.placements());
        placements.add(new Placement(place, "microprocessor", Side.PLAYER, 0));
        final World other = new World(new Board(board.name(),
                                                board.width(),
                                                board.height(),
                                                board.footprints(),
                                                board.traces(),
                                                placements,
                                                board.sources(),
                                                board.units()));
        final Commander orders = new Commander(input, other);
        final int maker = other.getColony(Side.PLAYER).getGrid().find(24.0, 27.0, 0.0);
        final Ring units = orders.getMarks().getRing();

        assertTrue(units.open(other, maker));

        units.update(other, view);
        for (int i = 0; i < 2; i++)
        {
            input.setPointer(0, units.getX(1), units.getY(1), true);
            input.press(PointerButton.LEFT);
            input.advance();
            orders.update(view, hud, STEP);
            input.release(PointerButton.LEFT);
            input.advance();
            orders.update(view, hud, STEP);

            assertTrue(units.isOpen());
            assertEquals(i + 1, other.getColony(Side.PLAYER).getWorkshop(maker).getCount());
        }
        assertEquals(UnitKind.SMELTER, other.getColony(Side.PLAYER).getWorkshop(maker).getCurrent());

        final int overclock = units.size() - 1;
        input.setPointer(0, units.getX(overclock), units.getY(overclock), true);
        for (int i = 0; i < 2; i++)
        {
            assertEquals(0.0, orders.getMarks().getRefusal(), PRECISION);

            input.press(PointerButton.LEFT);
            input.advance();
            orders.update(view, hud, STEP);
            input.release(PointerButton.LEFT);
            input.advance();
            orders.update(view, hud, STEP);

            assertEquals(Ring.WIDE_RADIUS, units.getRadius());
            assertTrue(other.getColony(Side.PLAYER).getOverclock().isRunning(maker));
        }
        // The second time it is not ready.
        assertTrue(orders.getMarks().getRefusal() > 0.0);
    }

    /**
     * Test that the choice of a component no Solderer can go and build shows it, and costs nothing.
     */
    @Test
    void testNoSolderer()
    {
        assertTrue(colony.order(0, 30.5, 20.5));
        assertTrue(colony.order(1, 30.5, 22.5));
        for (int i = 0; i < 6 * Game.RATE; i++)
        {
            world.update(STEP);
        }
        click(PointerButton.LEFT, FREE_X, FREE_Y);
        choose(0);

        assertTrue(ring.isOpen());
        assertTrue(marks.getRefusal() > 0.0);
        assertEquals(Colony.START_COPPER, colony.getCopper());
    }

    /**
     * Trip the section of the Transformer, which has no time to stay in the dark when the grid is asked directly.
     */
    private void trip()
    {
        colony.getGrid().trip(colony.getGrid().getSection(colony.getGrid().find(7.0, 16.0, 0.0)));

        assertTrue(colony.getBreaker().isTripped());
    }

    /**
     * Test that the key, the button of the gamepad and a press of the button of the interface reset what tripped.
     */
    @Test
    void testReset()
    {
        trip();
        press(Key.SPACE);

        assertFalse(colony.getBreaker().isTripped());

        trip();
        press(GamepadButton.Y);

        assertFalse(colony.getBreaker().isTripped());

        trip();
        tap(view.toCellX(640.0), view.toCellY(80.0));

        assertFalse(colony.getBreaker().isTripped());
    }

    /**
     * Test that the button of the reset takes the press for itself while it shows only, and that the view stays where
     * it is when the press slides.
     */
    @Test
    void testResetButton()
    {
        assertFalse(hud.isOnResetButton(640.0, 80.0));

        trip();

        assertTrue(hud.isOnResetButton(640.0, 80.0));
        assertTrue(hud.isOnResetButton(515.0, 70.0));
        assertFalse(hud.isOnResetButton(514.0, 80.0));
        assertFalse(hud.isOnResetButton(765.0, 80.0));
        assertFalse(hud.isOnResetButton(640.0, 69.0));
        assertFalse(hud.isOnResetButton(640.0, 118.0));

        marks.select(0);
        final double x = view.getCenterX();
        input.setPointer(0, 640.0, 80.0, true);
        input.press(PointerButton.LEFT);
        step(1);
        input.setPointer(0, 700.0, 80.0, true);
        step(1);
        input.release(PointerButton.LEFT);
        step(1);

        assertEquals(x, view.getCenterX(), PRECISION);
        assertEquals(0, marks.getSelected());
        assertTrue(colony.getBreaker().isTripped());
    }

    /**
     * Create a match on the board of the game with other units.
     * 
     * @param units The units.
     * @return The match.
     */
    private World createFight(UnitStart... units)
    {
        return new World(new Board(board.name(),
                                   board.width(),
                                   board.height(),
                                   board.footprints(),
                                   board.traces(),
                                   board.placements(),
                                   board.sources(),
                                   List.of(units)));
    }

    /**
     * Click with a button of the mouse on a cell, with other orders than those of the board.
     * 
     * @param orders The orders.
     * @param button The button.
     * @param x The cell, horizontally.
     * @param y The cell, vertically.
     */
    private void click(Commander orders, int button, double x, double y)
    {
        input.setPointer(0, frameX(x), frameY(y), true);
        input.press(button);
        input.advance();
        orders.update(view, hud, STEP);
        input.release(button);
        input.advance();
        orders.update(view, hud, STEP);
    }

    /**
     * Test that a press of a unit that fights selects those of its kind around it, that a second press keeps it alone,
     * and that an order goes to all that are selected.
     */
    @Test
    void testSquad()
    {
        final World fight = createFight(new UnitStart("static", Side.PLAYER, 14, 18),
                                        new UnitStart("static", Side.PLAYER, 16, 18),
                                        new UnitStart("arc-caster", Side.PLAYER, 15, 17),
                                        new UnitStart("static", Side.PLAYER, 14, 11),
                                        new UnitStart("static", Side.OPPONENT, 33, 13));
        final Commander orders = new Commander(input, fight);
        final Selection selection = orders.getMarks().getSelection();
        click(orders, PointerButton.LEFT, 14.5, 18.5);

        assertEquals(2, selection.size());
        assertEquals(0, orders.getMarks().getSelected());
        assertTrue(selection.contains(1));
        assertTrue(selection.hasFighter(fight));

        click(orders, PointerButton.RIGHT, 19.5, 21.5);

        assertTrue(fight.getUnit(0).isMoving());
        assertTrue(fight.getUnit(1).isMoving());
        assertFalse(fight.getUnit(2).isMoving());

        click(orders, PointerButton.LEFT, 14.5, 18.5);

        assertEquals(1, selection.size());

        click(orders, PointerButton.LEFT, 14.5, 18.5);

        assertEquals(2, selection.size());
    }

    /**
     * Test that the key, the button of the gamepad and the button of the interface select all the units that fight,
     * and that an order on an enemy sends them to attack it.
     */
    @Test
    void testArmy()
    {
        final World fight = createFight(new UnitStart("static", Side.PLAYER, 14, 18),
                                        new UnitStart("solderer", Side.PLAYER, 16, 18),
                                        new UnitStart("arc-caster", Side.PLAYER, 14, 11),
                                        new UnitStart("solderer", Side.OPPONENT, 33, 13));
        final Commander orders = new Commander(input, fight);
        final Selection selection = orders.getMarks().getSelection();
        for (final int button : new int[] {Key.F, GamepadButton.LEFT_SHOULDER})
        {
            orders.getMarks().select(World.NONE);
            input.press(button);
            input.advance();
            orders.update(view, hud, STEP);
            input.release(button);
            input.advance();
            orders.update(view, hud, STEP);

            assertEquals(2, selection.size());
            assertTrue(selection.contains(2));
        }

        orders.getMarks().select(World.NONE);
        assertTrue(hud.isOnArmyButton(340.0, 684.0));
        assertFalse(hud.isOnMenuButton(340.0, 684.0));
        click(orders, PointerButton.LEFT, view.toCellX(340.0), view.toCellY(684.0));

        assertEquals(2, selection.size());

        click(orders, PointerButton.RIGHT, 33.5, 13.5);

        assertEquals(Target.ofUnit(3), fight.getUnit(0).getFight().getTarget());
        assertEquals(Target.ofUnit(3), fight.getUnit(2).getFight().getTarget());

        final int transformer = colony.getGrid().find(41.0, 16.0, 0.0);
        view.center(41.0, 16.0);
        click(orders, PointerButton.RIGHT, 41.0, 16.0);

        assertEquals(transformer, fight.getUnit(0).getFight().getTarget());
        assertTrue(fight.getUnit(2).getFight().isOrdered());
    }

    /**
     * Test that the key, the button of the gamepad and the button of the interface change the mode of the Smelters, and
     * that a press of this button orders nothing on the board under it.
     */
    @Test
    void testSmelters()
    {
        final Prospector prospector = world.getProspector(Side.PLAYER);
        boolean automatic = prospector.isAutomatic();
        for (final int button : new int[] {Key.G, GamepadButton.RIGHT_SHOULDER})
        {
            input.press(button);
            step(2);
            input.release(button);
            step(1);
            automatic = !automatic;

            assertEquals(automatic, prospector.isAutomatic());
        }
        assertEquals(HudButton.SMELTERS, hud.findButton(394.0, 684.0));
        marks.select(0);
        click(commander, PointerButton.LEFT, view.toCellX(394.0), view.toCellY(684.0));

        assertNotEquals(automatic, prospector.isAutomatic());
        assertEquals(0, marks.getSelected());
    }

    /**
     * Test that the match that ended takes no order, and that a press starts another one only after a while.
     */
    @Test
    void testAgain()
    {
        final Board lost = new Board("lost",
                                     board.width(),
                                     board.height(),
                                     board.footprints(),
                                     board.traces(),
                                     List.of(new Placement(board.footprints().get(0), "transformer", Side.PLAYER, 0)),
                                     board.sources(),
                                     List.of());
        final World ended = new World(lost);
        ended.getColony(Side.PLAYER).getGrid().remove(0);
        ended.update(STEP);
        final Commander orders = new Commander(input, ended);

        assertEquals(Side.OPPONENT, ended.getWinner());

        click(orders, PointerButton.LEFT, FREE_X, FREE_Y);

        assertFalse(orders.isAgain());
        assertFalse(orders.getMarks().getRing().isOpen());

        for (int i = 0; i < 2 * Game.RATE; i++)
        {
            input.advance();
            orders.update(view, hud, STEP);
        }
        assertFalse(orders.isAgain());

        click(orders, PointerButton.LEFT, FREE_X, FREE_Y);

        assertTrue(orders.isAgain());
    }

    /**
     * Test the tip of a button under the mouse: it shows after a while, with the key of the keyboard, and hides once
     * the pointer leaves the button or the frame. A pointer that drags the board over it shows none.
     */
    @Test
    void testTipWithMouse()
    {
        final Tip tip = marks.getTip();
        input.setPointer(0, 340.0, 684.0, true);
        step(Game.RATE / 4);

        assertNull(tip.getShown());

        step(Game.RATE / 2);

        assertEquals(HudButton.ARMY, tip.getShown());
        assertEquals("F", tip.getKey());

        input.setPointer(0, 286.0, 684.0, true);
        step(1);

        assertNull(tip.getShown());

        step(Game.RATE);

        assertEquals(HudButton.MENU, tip.getShown());
        assertEquals("P", tip.getKey());

        input.setPointer(0, 286.0, 684.0, false);
        step(1);

        assertNull(tip.getShown());

        input.setPointer(0, 600.0, 400.0, true);
        input.press(PointerButton.LEFT);
        step(2);
        input.setPointer(0, 340.0, 684.0, true);
        step(Game.RATE);

        assertNull(tip.getShown());
    }

    /**
     * Test the tip of a button with a finger: a tap presses the button without tip, a finger that holds it shows the
     * tip without key and presses nothing once lifted, whatever the time it is lifted at.
     */
    @Test
    void testTipWithFinger()
    {
        final Tip tip = marks.getTip();
        trip();
        for (int steps = 1; steps < Game.RATE; steps++)
        {
            input.setPointer(0, 640.0, 80.0, true, true);
            input.press(PointerButton.LEFT);
            step(steps);
            final boolean shown = tip.getShown() != null;
            if (shown)
            {
                assertEquals(HudButton.RESET, tip.getShown());
                assertNull(tip.getKey());
            }
            input.setPointer(0, 640.0, 80.0, false, false);
            input.release(PointerButton.LEFT);
            step(1);

            assertNull(tip.getShown());
            assertEquals(shown, colony.getBreaker().isTripped(), "Lifted after " + steps);

            if (!shown)
            {
                trip();
            }
        }
        assertTrue(colony.getBreaker().isTripped());
    }

    /**
     * Test the tip of a button whose key is held, on each device, and that a button that does not show has none.
     */
    @Test
    void testTipWithKeys()
    {
        final Tip tip = marks.getTip();
        input.press(Key.F);
        step(Game.RATE);

        assertEquals(HudButton.ARMY, tip.getShown());
        assertEquals("F", tip.getKey());

        input.release(Key.F);
        step(1);

        assertNull(tip.getShown());

        input.press(GamepadButton.LEFT_SHOULDER);
        step(Game.RATE);

        assertEquals(HudButton.ARMY, tip.getShown());
        assertEquals("LB", tip.getKey());
        assertEquals("START", tip.getPadKey(HudButton.MENU));

        input.release(GamepadButton.LEFT_SHOULDER);
        input.press(Key.SPACE);
        step(Game.RATE);

        assertNull(tip.getShown());
    }

    /**
     * Test that a finger that holds a choice of the ring makes it the current one, whose tip shows, and orders
     * nothing.
     */
    @Test
    void testHeldChoice()
    {
        tap(FREE_X, FREE_Y);
        input.setPointer(0, ring.getX(2), ring.getY(2), true, true);
        input.press(PointerButton.LEFT);
        step(Game.RATE);

        assertEquals(2, ring.getCurrent());

        input.setPointer(0, ring.getX(2), ring.getY(2), false, false);
        input.release(PointerButton.LEFT);
        step(1);

        assertTrue(ring.isOpen());
        assertEquals(2, ring.getCurrent());
        assertEquals(Colony.START_COPPER, colony.getCopper());
    }
}
