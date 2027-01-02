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
package com.b3dgs.voltagedamper.menu;

import java.util.function.IntConsumer;

import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.WidgetCanvas;
import com.b3dgs.voltagedamper.save.Settings;
import com.b3dgs.voltagedamper.view.MenuPanel;

/**
 * A row whose value is a volume: left and right change it by one, and the pointer puts it where it is on the bar.
 */
final class LevelRow extends Row
{
    /** What takes a new value. */
    private final IntConsumer taker;
    /** The value. */
    private int level;

    /**
     * Create the row.
     * 
     * @param menu The menu.
     * @param page The name of its page.
     * @param key The key of its text.
     * @param taker What takes a new value.
     */
    LevelRow(Menu menu, String page, String key, IntConsumer taker)
    {
        super(menu, page, key);
        this.taker = taker;
    }

    /**
     * Set the value.
     * 
     * @param value The volume.
     */
    void setValue(int value)
    {
        level = value;
    }

    @Override
    void renderValue(WidgetCanvas canvas, MenuPanel panel, boolean focused)
    {
        panel.renderLevel(canvas.getCommands(),
                          level,
                          Settings.VOLUMES,
                          getX(),
                          getY(),
                          getWidth(),
                          getHeight());
    }

    @Override
    protected void onActivate()
    {
        // The pointer has already set the value, and a key has nothing to confirm
    }

    @Override
    protected boolean onShift(Direction direction, boolean pressed)
    {
        change(level + (direction == Direction.LEFT ? -1 : 1));
        return true;
    }

    @Override
    protected boolean onDrag(double px, double py, boolean pressed)
    {
        final double left = MenuPanel.getControl(getX(), getWidth());
        final double width = getX() + getWidth() - MenuPanel.getInset(getHeight()) - left;
        final double share = (px - left) / width;
        // A press on the text changes nothing, a slide that started on the bar goes past its end
        final boolean onBar = !pressed || share >= -1.0 / Settings.VOLUMES;
        if (onBar)
        {
            change((int) Math.ceil(share * Settings.VOLUMES));
        }
        return onBar;
    }

    /**
     * Change the value, within its limits.
     * 
     * @param wanted The volume wanted.
     */
    private void change(int wanted)
    {
        final int next = Math.max(0, Math.min(Settings.VOLUMES, wanted));
        if (next != level)
        {
            level = next;
            tellChanged();
            taker.accept(next);
        }
    }
}
