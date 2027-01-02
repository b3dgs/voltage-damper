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

/**
 * The tip of a button of the interface, shown once the player stays on the button: the mouse over it, a finger that
 * holds it, or its key held. The controls change it, its painter reads it.
 */
public final class Tip
{
    /** What the player points at a button with. */
    public enum Device
    {
        /** The mouse or the keyboard: the tip shows the key. */
        KEYBOARD,
        /** The gamepad: the tip shows its button. */
        GAMEPAD,
        /** A finger: the tip shows neither. */
        TOUCH
    }

    /** The time on a button before its tip, in seconds: a finger lifted after it no longer presses the button. */
    public static final double DELAY = 0.5;
    /** The count of the devices that have keys. */
    private static final int KEYED = 2;

    /** The name of the key of each button, for each device that has keys. */
    private final String[][] keys = new String[KEYED][HudButton.values().length];
    /** The button the player is on, <code>null</code> if none. */
    private HudButton button;
    /** What the player points with. */
    private Device device = Device.KEYBOARD;
    /** The time on the button, in seconds. */
    private double time;

    /**
     * Create the tip, hidden, without keys.
     */
    public Tip()
    {
        super();
    }

    /**
     * Set the names of the keys of a button.
     * 
     * @param of The button.
     * @param key The name of the key of the keyboard, <code>null</code> if it has none.
     * @param pad The name of the button of the gamepad, <code>null</code> if it has none.
     */
    public void setKeys(HudButton of, String key, String pad)
    {
        keys[Device.KEYBOARD.ordinal()][of.ordinal()] = key;
        keys[Device.GAMEPAD.ordinal()][of.ordinal()] = pad;
    }

    /**
     * Point at a button for one step, or at none, which hides the tip.
     * 
     * @param pointed The button, <code>null</code> for none.
     * @param with What the player points with.
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void point(HudButton pointed, Device with, double stepSeconds)
    {
        time = pointed == button ? time + stepSeconds : 0.0;
        button = pointed;
        device = with;
    }

    /**
     * Get the button whose tip shows.
     * 
     * @return The button, <code>null</code> if no tip shows.
     */
    public HudButton getShown()
    {
        return time >= DELAY ? button : null;
    }

    /**
     * Get the name of the key that does the same as the button whose tip shows, on what the player points with.
     * 
     * @return The name, <code>null</code> if there is none.
     */
    public String getKey()
    {
        return button == null || device == Device.TOUCH ? null : keys[device.ordinal()][button.ordinal()];
    }

    /**
     * Get the name of the button of the gamepad that does the same as a button of the interface.
     * 
     * @param of The button of the interface.
     * @return The name, <code>null</code> if there is none.
     */
    public String getPadKey(HudButton of)
    {
        return keys[Device.GAMEPAD.ordinal()][of.ordinal()];
    }
}
