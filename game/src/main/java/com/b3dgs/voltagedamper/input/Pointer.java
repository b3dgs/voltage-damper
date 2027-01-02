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

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.TouchGesture;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.view.Hud;
import com.b3dgs.voltagedamper.view.HudButton;
import com.b3dgs.voltagedamper.view.Ring;
import com.b3dgs.voltagedamper.view.Tip;

/**
 * Finds the button of the interface the player stays on, for its tip: the one whose key is held, on the keyboard or on
 * the gamepad, or else the one under the mouse or under the finger that holds it.
 */
final class Pointer
{
    /** The buttons of the interface. */
    private static final HudButton[] BUTTONS = HudButton.values();

    /** The state of the actions. */
    private final InputState input;
    /** The tip. */
    private final Tip tip;
    /** <code>true</code> if the last key of a button was pressed on the gamepad. */
    private boolean onPad;

    /**
     * Create the finder, and give the tip the names of the keys.
     * 
     * @param input The state of the actions.
     * @param tip The tip.
     */
    Pointer(InputState input, Tip tip)
    {
        super();
        this.input = input;
        this.tip = tip;
        for (final HudButton button : BUTTONS)
        {
            final int[] codes = input.getBindings().getCodes(getAction(button));
            tip.setKeys(button, getLabel(codes, false), getLabel(codes, true));
        }
    }

    /**
     * Get the action that does the same as a button.
     * 
     * @param button The button.
     * @return The action.
     */
    private static Action getAction(HudButton button)
    {
        return switch (button)
        {
            case THEME -> Controls.THEME;
            case ARMY -> Controls.ARMY;
            case SMELTERS -> Controls.SMELTERS;
            case RESET -> Controls.RESET;
        };
    }

    /**
     * Get the name of the first key of a device.
     * 
     * @param codes The codes of an action.
     * @param pad <code>true</code> for the gamepad, <code>false</code> for the keyboard.
     * @return The name, <code>null</code> if the device has none.
     */
    private static String getLabel(int[] codes, boolean pad)
    {
        String label = null;
        for (int i = 0; i < codes.length && label == null; i++)
        {
            if (pad ? InputCodes.isGamepad(codes[i]) : InputCodes.isKey(codes[i]))
            {
                label = InputCodes.getLabel(codes[i]);
            }
        }
        return label;
    }

    /**
     * Update the tip for one step.
     * 
     * @param hud The interface.
     * @param ring The ring, whose choices are over the interface.
     * @param gesture The gesture of the mouse or of the finger.
     * @param stepSeconds The duration of the step, in seconds.
     */
    void update(Hud hud, Ring ring, TouchGesture gesture, double stepSeconds)
    {
        final HudButton held = findHeld(hud);
        if (held == null)
        {
            final boolean touch = input.isPointerTouching(0);
            tip.point(findPointed(hud, ring, gesture), touch ? Tip.Device.TOUCH : Tip.Device.KEYBOARD, stepSeconds);
        }
        else
        {
            tip.point(held, onPad ? Tip.Device.GAMEPAD : Tip.Device.KEYBOARD, stepSeconds);
        }
    }

    /**
     * Find the button whose key is held.
     * 
     * @param hud The interface.
     * @return The button, <code>null</code> if none.
     */
    private HudButton findHeld(Hud hud)
    {
        HudButton held = null;
        for (int i = 0; i < BUTTONS.length && held == null; i++)
        {
            final Action action = getAction(BUTTONS[i]);
            if (input.wasPressed(action))
            {
                onPad = InputCodes.isGamepad(input.getPressedCode());
            }
            if (input.isDown(action) && hud.isShown(BUTTONS[i]))
            {
                held = BUTTONS[i];
            }
        }
        return held;
    }

    /**
     * Find the button under the pointer. A press that started elsewhere, as the one that drags the board, points at
     * none.
     * 
     * @param hud The interface.
     * @param ring The ring.
     * @param gesture The gesture.
     * @return The button, <code>null</code> if none.
     */
    private HudButton findPointed(Hud hud, Ring ring, TouchGesture gesture)
    {
        final double x = input.getPointerX(0);
        final double y = input.getPointerY(0);
        HudButton pointed = null;
        if (input.isPointerInside(0) && ring.find(x, y) == PowerGrid.NONE)
        {
            pointed = hud.findButton(x, y);
            final boolean pressed = gesture.isActive() || input.isDown(Controls.DRAG);
            if (pressed && hud.findButton(gesture.getStartX(), gesture.getStartY()) != pointed)
            {
                pointed = null;
            }
        }
        return pointed;
    }
}
