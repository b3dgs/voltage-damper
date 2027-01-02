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

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.ui.UiActions;
import com.b3dgs.lionengine.ui.UiTheme;
import com.b3dgs.lionengine.ui.WidgetState;
import com.b3dgs.voltagedamper.input.Controls;

/**
 * The actions and the look the widgets of the engine ask for. The rows of the game draw themselves, so it fills
 * nothing, and its font is one empty pixel.
 */
final class Widgets
{
    /** The actions of the menus. */
    static final UiActions ACTIONS = new UiActions(Controls.MENU_UP,
                                                   Controls.MENU_DOWN,
                                                   Controls.MENU_LEFT,
                                                   Controls.MENU_RIGHT,
                                                   Controls.MENU_CONFIRM,
                                                   Controls.MENU_BACK,
                                                   Controls.MENU_CLICK);
    /** The name of the picture of the font. */
    private static final ResourceKey FONT = new ResourceKey("menu-font");

    /**
     * Create the theme of the widgets.
     * 
     * @param sheets What holds its font, released by its owner.
     * @return The theme.
     */
    static UiTheme createTheme(SheetGroup sheets)
    {
        final PixelBuffer pixel = new PixelBuffer(1, 1);
        UiTheme theme = new UiTheme(new BitmapFont(sheets.add(FONT, "empty", pixel, new SheetGrid(1, 1)), "?", 1));
        for (final WidgetState state : WidgetState.values())
        {
            theme = theme.withFillColor(state, UiTheme.NO_FILL);
        }
        return theme;
    }

    /**
     * Private constructor.
     */
    private Widgets()
    {
        throw new UnsupportedOperationException();
    }
}
