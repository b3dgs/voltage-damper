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
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.voltagedamper.Game;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.BoardLoader;
import com.b3dgs.voltagedamper.view.BoardView;
import com.b3dgs.voltagedamper.view.Hud;
import com.b3dgs.voltagedamper.view.Theme;
import com.b3dgs.voltagedamper.world.World;

/**
 * Test {@link Controls}: what each device does to the view.
 */
final class ControlsTest
{
    /** The theme of the tests, the default one of the game. */
    private static final Theme THEME = new Theme("green", 0x0D5238, 0x1B1F26, 0x747C88, 0xFFF4E0, 0xFFB040, 0x50E0FF,
                                                 0xD6AC4A, 0xFF9A1E);
    /** Precision of a place. */
    private static final double PRECISION = 1.0E-6;
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / Game.RATE;

    /** The game resources. */
    private final Resources resources = Game.createResources();
    /** The board of the game. */
    private final Board board = BoardLoader.load(resources, "radio");
    /** The view, on a frame of 1280 by 720. */
    private final BoardView view = new BoardView(board.width(), board.height());
    /** The interface, which needs no picture to place its map. */
    private final Hud hud = new Hud(board, new World(board), null, null, THEME);
    /** The controls. */
    private final Controls controls = new Controls(resources);
    /** The state of the actions. */
    private final InputState input = controls.getInput();

    /**
     * Create the test.
     */
    ControlsTest()
    {
        super();
        view.resize(1280, 720);
        hud.resize(1280, 720);
    }

    /**
     * Play steps, the state advanced before each one as the launcher does.
     * 
     * @param count The number of steps.
     */
    private void step(int count)
    {
        for (int i = 0; i < count; i++)
        {
            input.advance();
            controls.update(view, hud, STEP);
        }
    }

    /**
     * Test that the game declares the actions its file binds.
     */
    @Test
    void testActions()
    {
        assertEquals(25, Controls.getActions().size());
        assertTrue(Controls.getActions().contains(Controls.PAN_X));
        assertEquals(Controls.getActions(), input.getBindings().getActions());
    }

    /**
     * Test that the keys move the view, at the speed of the default zoom, and bring it home.
     */
    @Test
    void testKeys()
    {
        input.press(Key.RIGHT);
        input.press(Key.W);
        step(Game.RATE / 10);

        assertEquals(24.0 + Controls.PAN_SPEED / 10.0, view.getCenterX(), PRECISION);
        assertEquals(16.0 + Controls.PAN_SPEED / 10.0, view.getCenterY(), PRECISION);

        input.release(Key.RIGHT);
        input.release(Key.W);
        input.press(Key.A);
        input.press(Key.DOWN);
        step(Game.RATE / 10);

        assertEquals(24.0, view.getCenterX(), PRECISION);
        assertEquals(16.0, view.getCenterY(), PRECISION);

        input.release(Key.A);
        input.release(Key.DOWN);
        input.press(Key.EQUAL);
        step(Game.RATE / 2);

        assertEquals(BoardView.DEFAULT_ZOOM * Math.sqrt(Controls.ZOOM_RATE), view.getZoom(), PRECISION);
        assertEquals(24.0, view.getCenterX(), PRECISION);

        input.release(Key.EQUAL);
        input.press(Key.MINUS);
        step(Game.RATE);

        assertTrue(view.getZoom() < BoardView.DEFAULT_ZOOM);

        input.release(Key.MINUS);
        input.press(Key.HOME);
        step(1);

        assertEquals(BoardView.DEFAULT_ZOOM, view.getZoom(), PRECISION);
    }

    /**
     * Test that the right stick and the triggers of a gamepad move and zoom the view.
     */
    @Test
    void testGamepad()
    {
        input.setAxis(GamepadAxis.RIGHT_X, 1.0);
        input.setAxis(GamepadAxis.RIGHT_Y, 1.0);
        step(Game.RATE / 10);

        assertTrue(view.getCenterX() > 24.0);
        assertTrue(view.getCenterY() < 16.0);

        input.setAxis(GamepadAxis.RIGHT_X, 0.0);
        input.setAxis(GamepadAxis.RIGHT_Y, 0.0);
        input.setAxis(GamepadAxis.RIGHT_TRIGGER, 1.0);
        step(Game.RATE / 10);

        assertTrue(view.getZoom() > BoardView.DEFAULT_ZOOM);

        input.setAxis(GamepadAxis.RIGHT_TRIGGER, 0.0);
        input.setAxis(GamepadAxis.LEFT_TRIGGER, 1.0);
        step(Game.RATE);

        assertTrue(view.getZoom() < BoardView.DEFAULT_ZOOM);
    }

    /**
     * Test that a notch of the wheel zooms smoothly on the cell under the pointer.
     */
    @Test
    void testWheel()
    {
        input.setPointer(0, 1000.0, 300.0, true);
        step(1);
        final double cellX = view.toCellX(1000.0);
        final double cellY = view.toCellY(300.0);
        input.press(PointerButton.WHEEL_UP);
        input.release(PointerButton.WHEEL_UP);
        step(Game.RATE);

        assertEquals(BoardView.DEFAULT_ZOOM * Controls.NOTCH, view.getZoom(), PRECISION);
        assertEquals(cellX, view.toCellX(1000.0), PRECISION);
        assertEquals(cellY, view.toCellY(300.0), PRECISION);

        input.press(PointerButton.WHEEL_DOWN);
        input.release(PointerButton.WHEEL_DOWN);
        step(Game.RATE);

        assertEquals(BoardView.DEFAULT_ZOOM, view.getZoom(), PRECISION);
    }

    /**
     * Test that a held pointer drags the board with it, each new press starting from its own place.
     */
    @Test
    void testDrag()
    {
        input.setPointer(0, 640.0, 360.0, true);
        input.press(PointerButton.LEFT);
        step(1);
        input.setPointer(0, 608.0, 424.0, true);
        step(1);

        assertEquals(25.0, view.getCenterX(), PRECISION);
        assertEquals(18.0, view.getCenterY(), PRECISION);

        input.release(PointerButton.LEFT);
        step(1);
        input.setPointer(0, 900.0, 100.0, true);
        step(1);
        input.press(PointerButton.MIDDLE);
        step(2);

        assertEquals(25.0, view.getCenterX(), PRECISION);
        assertEquals(18.0, view.getCenterY(), PRECISION);
    }

    /**
     * Test that a pointer held on the map puts the view where it points, and keeps doing so when it leaves the map.
     */
    @Test
    void testMap()
    {
        input.setPointer(0, 19.0 + 30.0 * 4.0, 573.0 + 20.0 * 4.0, true);
        input.press(PointerButton.LEFT);
        step(1);

        assertEquals(30.0, view.getCenterX(), PRECISION);
        assertEquals(12.0, view.getCenterY(), PRECISION);

        input.setPointer(0, 19.0 + 26.0 * 4.0, 500.0, true);
        step(1);

        assertEquals(26.0, view.getCenterX(), PRECISION);
        assertEquals(22.75, view.getCenterY(), PRECISION);
    }

    /**
     * Test that two fingers move and zoom the view at once, and that the finger left after them starts a new drag.
     */
    @Test
    void testPinch()
    {
        input.setPointer(0, 540.0, 360.0, true, true);
        input.press(PointerButton.LEFT);
        input.setPointer(1, 740.0, 360.0, true, true);
        step(1);
        final double cellX = view.toCellX(640.0);
        final double cellY = view.toCellY(360.0);
        input.setPointer(0, 440.0, 360.0, true, true);
        input.setPointer(1, 840.0, 360.0, true, true);
        step(1);

        assertEquals(2.0 * BoardView.DEFAULT_ZOOM, view.getZoom(), PRECISION);
        assertEquals(cellX, view.toCellX(640.0), PRECISION);
        assertEquals(cellY, view.toCellY(360.0), PRECISION);

        input.setPointer(0, 440.0, 392.0, true, true);
        input.setPointer(1, 840.0, 392.0, true, true);
        step(1);

        assertEquals(cellY, view.toCellY(392.0), PRECISION);

        input.setPointer(1, 840.0, 392.0, false, false);
        step(1);
        final double centerX = view.getCenterX();
        input.setPointer(0, 504.0, 392.0, true, true);
        step(1);

        assertEquals(centerX - 1.0, view.getCenterX(), PRECISION);
    }

    /**
     * Test that the key of the themes asks for a change once.
     */
    @Test
    void testTheme()
    {
        step(1);

        assertFalse(controls.takeThemeChange());

        input.press(Key.T);
        step(1);
        input.release(Key.T);
        step(1);

        assertTrue(controls.takeThemeChange());
        assertFalse(controls.takeThemeChange());
        assertFalse(controls.takePause());
    }

    /**
     * Test that the keys of the pause ask for it once, and that a tap of the button of the interface does too. A
     * press that is held or dragged from it changes nothing, and does not move the view.
     */
    @Test
    void testPause()
    {
        for (final int button : new int[] {Key.P, Key.PAUSE, Key.BACK, GamepadButton.START})
        {
            input.press(button);
            step(1);
            input.release(button);
            step(1);

            assertTrue(controls.takePause());
            assertFalse(controls.takePause());
        }

        input.setPointer(0, 286.0, 684.0, true);
        input.press(PointerButton.LEFT);
        step(2);

        assertFalse(controls.takePause());

        input.release(PointerButton.LEFT);
        step(1);

        assertTrue(controls.takePause());
        assertFalse(controls.takePause());

        input.press(PointerButton.LEFT);
        step(Game.RATE);
        input.release(PointerButton.LEFT);
        step(1);

        assertFalse(controls.takePause());

        input.press(PointerButton.LEFT);
        step(2);
        input.setPointer(0, 386.0, 584.0, true);
        step(1);
        input.release(PointerButton.LEFT);
        step(1);

        assertFalse(controls.takePause());
        assertEquals(24.0, view.getCenterX(), PRECISION);
        assertEquals(16.0, view.getCenterY(), PRECISION);

        input.setPointer(0, 386.0, 584.0, true);
        input.press(PointerButton.LEFT);
        step(1);

        assertFalse(controls.takePause());
    }
}
