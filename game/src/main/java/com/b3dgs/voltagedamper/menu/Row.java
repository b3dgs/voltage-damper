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

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.ui.CustomWidget;
import com.b3dgs.lionengine.ui.WidgetCanvas;
import com.b3dgs.lionengine.ui.WidgetState;
import com.b3dgs.voltagedamper.view.MenuPanel;

/**
 * A row of a menu: a text, and for some of them a value the player changes.
 */
abstract class Row extends CustomWidget
{
    /** The menu, which has what draws it. */
    private final Menu menu;
    /** The key of its text. */
    private final String key;

    /**
     * Create the row.
     * 
     * @param menu The menu.
     * @param page The name of its page, since a text can be on several ones.
     * @param key The key of its text.
     */
    Row(Menu menu, String page, String key)
    {
        super(page + '/' + key, key);
        this.menu = menu;
        this.key = key;
    }

    /**
     * Take the texts of a language.
     * 
     * @param strings The texts.
     */
    void translate(StringTable strings)
    {
        setLabel(strings.get(key));
    }

    /**
     * Add the value to the commands.
     * 
     * @param canvas Where it is drawn.
     * @param panel What draws it.
     * @param focused <code>true</code> if the row has the focus.
     */
    abstract void renderValue(WidgetCanvas canvas, MenuPanel panel, boolean focused);

    @Override
    protected final void draw(WidgetCanvas canvas, WidgetState state)
    {
        final MenuPanel panel = menu.getPanel();
        final boolean focused = state == WidgetState.FOCUSED || state == WidgetState.PRESSED;
        panel.renderRow(canvas.getCommands(),
                        getLabel(),
                        getX(),
                        getY(),
                        getWidth(),
                        getHeight(),
                        focused,
                        state == WidgetState.PRESSED);
        renderValue(canvas, panel, focused);
    }
}
