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

import com.b3dgs.voltagedamper.world.World;

/**
 * What the player points at on the board: the selected units, the cursor of the gamepad, the ring of what
 * can be ordered on a footprint, and the last order refused.
 * The controls change it, the painters read it.
 */
public final class Marks
{
    /** Time a refused order shows, in seconds. */
    public static final double REFUSAL_TIME = 0.6;

    /** Time a hint shows, in seconds. */
    public static final double HINT_TIME = 4.0;

    /** What can be ordered on a footprint. */
    private final Ring ring = new Ring();
    /** The tip of a button of the interface. */
    private final Tip tip = new Tip();
    /** The selected units. */
    private final Selection selection = new Selection();
    /** <code>true</code> while the gamepad is used. */
    private boolean cursorShown;
    /** The cursor of the gamepad, horizontally, in cells. */
    private double cursorX;
    /** The cursor of the gamepad, vertically, in cells. */
    private double cursorY;
    /** What is left of the time of the refused order, in seconds. */
    private double refusal;
    /** The place of the refused order, horizontally, in cells. */
    private double refusedX;
    /** The place of the refused order, vertically, in cells. */
    private double refusedY;
    /** What is left of the time the missing copper shows, in seconds. */
    private double shortage;
    /** The orders obeyed. */
    private int orders;
    /** What is left of the time of the hint, in seconds. */
    private double hinting;
    /** What the interface tells the player, <code>null</code> for nothing. */
    private Hint hint;
    /** The footprint the hint is about. */
    private int hinted;

    /**
     * Create the marks: no unit selected, no cursor.
     */
    public Marks()
    {
        super();
    }

    /**
     * Advance by one fixed step.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(double stepSeconds)
    {
        refusal = Math.max(0.0, refusal - stepSeconds);
        shortage = Math.max(0.0, shortage - stepSeconds);
        hinting = Math.max(0.0, hinting - stepSeconds);
    }

    /**
     * Select one unit alone.
     * 
     * @param unit The rank of the unit, {@link World#NONE} for none.
     */
    public void select(int unit)
    {
        selection.clear();
        if (unit != World.NONE)
        {
            selection.add(unit);
        }
    }

    /**
     * Show that an order is refused.
     * 
     * @param x Its place, horizontally, in cells.
     * @param y Its place, vertically, in cells.
     */
    public void refuse(double x, double y)
    {
        refusal = REFUSAL_TIME;
        refusedX = x;
        refusedY = y;
    }

    /**
     * Count an order that is obeyed.
     */
    public void obey()
    {
        orders++;
    }

    /**
     * Get the number of orders obeyed since the start of the match.
     * 
     * @return The count.
     */
    public int getOrders()
    {
        return orders;
    }

    /**
     * Show that the copper is missing for an order.
     */
    public void lack()
    {
        shortage = REFUSAL_TIME;
    }

    /**
     * Tell the player something about a footprint.
     * 
     * @param told What to tell.
     * @param footprint The footprint.
     */
    public void tell(Hint told, int footprint)
    {
        hint = told;
        hinted = footprint;
        hinting = HINT_TIME;
    }

    /**
     * Tell the player nothing any more.
     */
    public void hush()
    {
        hinting = 0.0;
    }

    /**
     * Get what the interface tells the player.
     * 
     * @return The hint, <code>null</code> for none.
     */
    public Hint getHint()
    {
        return hinting > 0.0 ? hint : null;
    }

    /**
     * Get the footprint the hint is about.
     * 
     * @return The footprint.
     */
    public int getHinted()
    {
        return hinted;
    }

    /**
     * Show the cursor of the gamepad at a place.
     * 
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     */
    public void showCursor(double x, double y)
    {
        cursorShown = true;
        cursorX = x;
        cursorY = y;
    }

    /**
     * Hide the cursor of the gamepad.
     */
    public void hideCursor()
    {
        cursorShown = false;
    }

    /**
     * Get the ring of what can be ordered on a footprint.
     * 
     * @return The ring.
     */
    public Ring getRing()
    {
        return ring;
    }

    /**
     * Get the tip of a button of the interface.
     * 
     * @return The tip.
     */
    public Tip getTip()
    {
        return tip;
    }

    /**
     * Get how much of the missing copper still shows.
     * 
     * @return The share of its time left, from 1 to 0 for none.
     */
    public double getShortage()
    {
        return shortage / REFUSAL_TIME;
    }

    /**
     * Get the selected units.
     * 
     * @return The selection.
     */
    public Selection getSelection()
    {
        return selection;
    }

    /**
     * Get the first selected unit.
     * 
     * @return The rank of the unit, {@link World#NONE} if none.
     */
    public int getSelected()
    {
        return selection.size() == 0 ? World.NONE : selection.get(0);
    }

    /**
     * Check if the cursor of the gamepad shows.
     * 
     * @return <code>true</code> if it does.
     */
    public boolean isCursorShown()
    {
        return cursorShown;
    }

    /**
     * Get the horizontal place of the cursor.
     * 
     * @return The place in cells.
     */
    public double getCursorX()
    {
        return cursorX;
    }

    /**
     * Get the vertical place of the cursor.
     * 
     * @return The place in cells.
     */
    public double getCursorY()
    {
        return cursorY;
    }

    /**
     * Get how much of the refused order still shows.
     * 
     * @return The share of its time left, from 1 to 0 for none.
     */
    public double getRefusal()
    {
        return refusal / REFUSAL_TIME;
    }

    /**
     * Get the horizontal place of the refused order.
     * 
     * @return The place in cells.
     */
    public double getRefusedX()
    {
        return refusedX;
    }

    /**
     * Get the vertical place of the refused order.
     * 
     * @return The place in cells.
     */
    public double getRefusedY()
    {
        return refusedY;
    }
}
