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

import com.b3dgs.lionengine.ui.WidgetCanvas;
import com.b3dgs.voltagedamper.view.MenuPanel;

/**
 * A row that does something.
 */
final class ActionRow extends Row
{
    /** What it does. */
    private final Runnable action;

    /**
     * Create the row.
     * 
     * @param menu The menu.
     * @param page The name of its page.
     * @param key The key of its text.
     * @param action What it does.
     */
    ActionRow(Menu menu, String page, String key, Runnable action)
    {
        super(menu, page, key);
        this.action = action;
    }

    @Override
    void renderValue(WidgetCanvas canvas, MenuPanel panel, boolean focused)
    {
        // It has no value
    }

    @Override
    protected void onActivate()
    {
        tellActivated();
        action.run();
    }
}
