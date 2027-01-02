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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.voltagedamper.view.BoardView;
import com.b3dgs.voltagedamper.view.MenuPanel;

/**
 * A page of the menus: its name over a case, with its rows one under the other, in the middle of the frame.
 */
final class Sheet
{
    /** Height of a row, in reference pixels: what a finger needs. */
    private static final double ROW = 50.0;
    /** Width of the case, in reference pixels. */
    private static final double WIDTH = 560.0;
    /** Space between the case and its rows, in reference pixels. */
    private static final double PADDING = 12.0;
    /** Space between the name and the case, in reference pixels. */
    private static final double SPACE = 36.0;

    /** The menu. */
    private final Menu menu;
    /** The page of the engine. */
    private final Page page;
    /** The key of the name. */
    private final String heading;
    /** The height of the letters of the name, in reference pixels. */
    private final double letters;
    /** The rows. */
    private final List<Row> rows = new ArrayList<>();
    /** The name. */
    private String name;
    /** The middle of the frame, horizontally, in pixels. */
    private double center;
    /** The top of the case, in pixels. */
    private double top;
    /** Pixels of the frame per reference pixel. */
    private double unit = 1.0;

    /**
     * Create the page, empty.
     * 
     * @param menu The menu.
     * @param screen What shows it.
     * @param heading The key of its name.
     * @param letters The height of the letters of its name, in reference pixels.
     */
    Sheet(Menu menu, UiScreen screen, String heading, double letters)
    {
        super();
        this.menu = menu;
        this.heading = heading;
        this.letters = letters;
        name = heading;
        page = new Page(screen);
        page.setWrap(true);
    }

    /**
     * Add a row that does something.
     * 
     * @param key The key of its text.
     * @param action What it does.
     */
    void add(String key, Runnable action)
    {
        add(new ActionRow(menu, heading, key, action));
    }

    /**
     * Add a row.
     * 
     * @param row The row.
     */
    void add(Row row)
    {
        rows.add(row);
        page.add(row);
    }

    /**
     * Take the texts of a language.
     * 
     * @param strings The texts.
     */
    void translate(StringTable strings)
    {
        name = strings.get(heading);
        for (final Row row : rows)
        {
            row.translate(strings);
        }
    }

    /**
     * Lay the page out for a frame: it takes its sizes from the height, or from the width of a narrow frame.
     * 
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     */
    void resize(int width, int height)
    {
        unit = Math.min(height / (double) BoardView.REFERENCE_HEIGHT, width / (WIDTH + 2.0 * SPACE));
        center = width / 2.0;
        final double above = (letters + SPACE) * unit;
        top = (height - above - getHeight()) / 2.0 + above;
        page.column((int) Math.round(center + (PADDING - WIDTH / 2.0) * unit),
                    (int) Math.round(top + PADDING * unit),
                    (int) Math.round((WIDTH - 2.0 * PADDING) * unit),
                    getRow(),
                    0);
    }

    /**
     * Add the page to the commands, without its rows, which the engine draws over it.
     * 
     * @param commands The commands of the frame.
     * @param panel What draws it.
     */
    void render(CommandBuffer commands, MenuPanel panel)
    {
        panel.renderTitle(commands, name, center, top - SPACE * unit, letters * unit);
        panel.renderCase(commands, center - WIDTH / 2.0 * unit, top, WIDTH * unit, getHeight(), unit);
    }

    /**
     * Get the page of the engine.
     * 
     * @return The page.
     */
    Page getPage()
    {
        return page;
    }

    /**
     * Get the key of the name.
     * 
     * @return The key.
     */
    String getHeading()
    {
        return heading;
    }

    /**
     * Get the height of a row.
     * 
     * @return The height, in pixels.
     */
    private int getRow()
    {
        return (int) Math.round(ROW * unit);
    }

    /**
     * Get the height of the case.
     * 
     * @return The height, in pixels.
     */
    private double getHeight()
    {
        return rows.size() * getRow() + 2.0 * PADDING * unit;
    }
}
