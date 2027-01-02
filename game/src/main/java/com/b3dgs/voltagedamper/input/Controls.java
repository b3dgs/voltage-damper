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

import java.util.List;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionSet;
import com.b3dgs.lionengine.input.BindingsLoader;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.PinchGesture;
import com.b3dgs.lionengine.input.TouchGesture;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.voltagedamper.view.BoardView;
import com.b3dgs.voltagedamper.view.Hud;

/**
 * The actions of the player, bound in the file {@code input/controls.json} of the game resources, and what they do to
 * the view ({@link Commander} gives the orders): the keys, the right stick and the triggers of a gamepad move and zoom
 * it, the wheel zooms on the pointer, a held pointer drags the board or moves the view on the map, two fingers move
 * and zoom at once, a key or the button of the interface changes the theme.
 */
public final class Controls
{
    /** The actions of the game. */
    private static final ActionSet ACTIONS = new ActionSet();
    /** Move the view to the right, or to the left below zero. */
    public static final Action PAN_X = ACTIONS.analog("pan_x");
    /** Move the view up, or down below zero. */
    public static final Action PAN_Y = ACTIONS.analog("pan_y");
    /** Come closer while held, or go farther below zero. */
    public static final Action ZOOM = ACTIONS.analog("zoom");
    /** Come closer by one notch, on the pointer. */
    public static final Action ZOOM_IN = ACTIONS.digital("zoom_in");
    /** Go farther by one notch, from the pointer. */
    public static final Action ZOOM_OUT = ACTIONS.digital("zoom_out");
    /** Drag the board, or move the view on the map, with the pointer. */
    public static final Action DRAG = ACTIONS.digital("drag");
    /** Order the selected unit to go where the pointer is. */
    public static final Action ORDER = ACTIONS.digital("order");
    /** Move the cursor of the gamepad to the right, or to the left below zero. */
    public static final Action CURSOR_X = ACTIONS.analog("cursor_x");
    /** Move the cursor of the gamepad up, or down below zero. */
    public static final Action CURSOR_Y = ACTIONS.analog("cursor_y");
    /** Select the unit, or open the ring of the footprint, under the cursor of the gamepad. */
    public static final Action CURSOR_SELECT = ACTIONS.digital("cursor_select");
    /** Order the selected unit to go where the cursor of the gamepad is. */
    public static final Action CURSOR_ORDER = ACTIONS.digital("cursor_order");
    /** Change the theme of the colors. */
    public static final Action THEME = ACTIONS.digital("theme");
    /** Close what is open, or select nothing. */
    public static final Action CANCEL = ACTIONS.digital("cancel");
    /** Arm again what an overload tripped. */
    public static final Action RESET = ACTIONS.digital("reset");
    /** Select all the units that fight. */
    public static final Action ARMY = ACTIONS.digital("army");
    /** Change the mode of the Smelters, automatic or manual. */
    public static final Action SMELTERS = ACTIONS.digital("smelters");
    /** Go back to the default view. */
    public static final Action HOME = ACTIONS.digital("home");
    /** Stop the match and open the menu of the pause. */
    public static final Action PAUSE = ACTIONS.digital("pause");
    /** Go to the row above in a menu. */
    public static final Action MENU_UP = ACTIONS.digital("menu_up");
    /** Go to the row below in a menu. */
    public static final Action MENU_DOWN = ACTIONS.digital("menu_down");
    /** Take the previous value of a row, or lower it. */
    public static final Action MENU_LEFT = ACTIONS.digital("menu_left");
    /** Take the next value of a row, or raise it. */
    public static final Action MENU_RIGHT = ACTIONS.digital("menu_right");
    /** Do what the row of a menu does. */
    public static final Action MENU_CONFIRM = ACTIONS.digital("menu_confirm");
    /** Go back to the previous page of a menu. */
    public static final Action MENU_BACK = ACTIONS.digital("menu_back");
    /** Press a row of a menu with the pointer. */
    public static final Action MENU_CLICK = ACTIONS.digital("menu_click");
    /** The file of the bindings. */
    public static final ResourceKey BINDINGS = new ResourceKey("input/controls.json");
    /** Speed of the view at the default zoom, in cells per second. */
    public static final double PAN_SPEED = 22.0;
    /** What a held zoom multiplies the zoom by in one second. */
    public static final double ZOOM_RATE = 3.0;
    /** What a notch multiplies the zoom by. */
    public static final double NOTCH = 1.25;

    /** The state of the actions. */
    private final InputState input;
    /** The pinch of two fingers. */
    private final PinchGesture pinch = new PinchGesture();
    /** The tap of a finger, or the click of the mouse. */
    private final TouchGesture gesture = new TouchGesture();
    /** <code>true</code> while a pointer drags. */
    private boolean dragging;
    /** <code>true</code> if the drag started on a button, which it does not move. */
    private boolean onButton;
    /** <code>true</code> once a change of theme is asked and not taken yet. */
    private boolean themeAsked;
    /** <code>true</code> once the pause is asked and not taken yet. */
    private boolean pauseAsked;
    /** <code>true</code> if the drag started on the map. */
    private boolean onMap;
    /** The last place of the pointer that drags, horizontally. */
    private double lastX;
    /** The last place of the pointer that drags, vertically. */
    private double lastY;

    /**
     * Get the actions of the game, those its file of bindings binds.
     * 
     * @return The actions.
     */
    public static List<Action> getActions()
    {
        return ACTIONS.getActions();
    }

    /**
     * Create the controls with the bindings of the game.
     * 
     * @param resources The game resources.
     * @throws com.b3dgs.lionengine.DefinitionException If the file of the bindings is invalid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the file of the bindings cannot be read.
     */
    public Controls(Resources resources)
    {
        super();
        input = new InputState(new BindingsLoader(resources).load(BINDINGS, ACTIONS.getActions()));
    }

    /**
     * Get the state of the actions, which the launcher feeds from the devices and advances before each step.
     * 
     * @return The state.
     */
    public InputState getInput()
    {
        return input;
    }

    /**
     * Apply the actions of one fixed step to the view, then advance its zoom.
     * 
     * @param view The view.
     * @param hud The interface, whose map moves the view.
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(BoardView view, Hud hud, double stepSeconds)
    {
        pinch.update(input);
        gesture.update(input, stepSeconds);
        pauseAsked |= gesture.wasTapped() && hud.isOnMenuButton(gesture.getStartX(), gesture.getStartY());
        if (pinch.isActive())
        {
            dragging = false;
            if (!pinch.wasStarted())
            {
                view.panPixels(-pinch.getMoveX(), -pinch.getMoveY());
                view.zoomNow(pinch.getScale(), pinch.getCenterX(), pinch.getCenterY());
            }
        }
        else if (input.isDown(DRAG))
        {
            drag(view, hud);
        }
        else
        {
            dragging = false;
        }
        applyActions(view, stepSeconds);
        view.update(stepSeconds);
    }

    /**
     * Apply the actions of the keys, of the wheel and of a gamepad to the view.
     * 
     * @param view The view.
     * @param stepSeconds The duration of the step, in seconds.
     */
    private void applyActions(BoardView view, double stepSeconds)
    {
        final double speed = PAN_SPEED * BoardView.DEFAULT_ZOOM / view.getZoom() * stepSeconds;
        final double panX = input.getValue(PAN_X);
        final double panY = input.getValue(PAN_Y);
        if (Double.compare(panX, 0.0) != 0 || Double.compare(panY, 0.0) != 0)
        {
            view.pan(panX * speed, panY * speed);
        }
        final double zoom = input.getValue(ZOOM);
        if (Double.compare(zoom, 0.0) != 0)
        {
            final double factor = Math.pow(ZOOM_RATE, zoom * stepSeconds);
            view.zoomNow(factor, view.getFrameWidth() / 2.0, view.getFrameHeight() / 2.0);
        }
        if (input.wasPressed(ZOOM_IN))
        {
            view.zoomTo(NOTCH, input.getPointerX(0), input.getPointerY(0));
        }
        if (input.wasPressed(ZOOM_OUT))
        {
            view.zoomTo(1.0 / NOTCH, input.getPointerX(0), input.getPointerY(0));
        }
        if (input.wasPressed(HOME))
        {
            view.home();
        }
        themeAsked |= input.wasPressed(THEME);
        pauseAsked |= input.wasPressed(PAUSE);
    }

    /**
     * Take the pause asked since the last call, by its action or by the button of the interface.
     * 
     * @return <code>true</code> if it was asked.
     */
    public boolean takePause()
    {
        final boolean asked = pauseAsked;
        pauseAsked = false;
        return asked;
    }

    /**
     * Take the change of theme asked since the last call.
     * 
     * @return <code>true</code> if a change was asked.
     */
    public boolean takeThemeChange()
    {
        final boolean asked = themeAsked;
        themeAsked = false;
        return asked;
    }

    /**
     * Follow the pointer that drags: on the map it puts the view where it points, elsewhere the board follows it.
     * 
     * @param view The view.
     * @param hud The interface.
     */
    private void drag(BoardView view, Hud hud)
    {
        final double x = input.getPointerX(0);
        final double y = input.getPointerY(0);
        if (!dragging || input.wasPressed(DRAG))
        {
            dragging = true;
            onMap = hud.isOnMap(x, y);
            onButton = hud.findButton(x, y) != null;
        }
        else if (!onMap && !onButton)
        {
            view.panPixels(lastX - x, lastY - y);
        }
        if (onMap)
        {
            view.center(hud.toCellX(x), hud.toCellY(y));
        }
        lastX = x;
        lastY = y;
    }
}
