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

import java.util.List;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.WidgetCanvas;
import com.b3dgs.voltagedamper.view.MenuPanel;

/**
 * A row whose value is one of several names: left and right go to the previous and the next one, a press to the next
 * one, and the first one comes after the last one.
 */
final class ChoiceRow extends Row
{
    /** The names of the values. */
    private final List<String> values;
    /** What tells the key of the text of a value, <code>null</code> if the text never changes. */
    private final UnaryOperator<String> keys;
    /** What takes a new value. */
    private final Consumer<String> taker;
    /** The texts of the values. */
    private final String[] texts;
    /** The rank of the value. */
    private int rank;

    /**
     * Create the row.
     * 
     * @param menu The menu.
     * @param page The name of its page.
     * @param key The key of its text.
     * @param values The names of the values.
     * @param keys What tells the key of the text of a value.
     * @param taker What takes a new value.
     */
    ChoiceRow(Menu menu,
              String page,
              String key,
              List<String> values,
              UnaryOperator<String> keys,
              Consumer<String> taker)
    {
        super(menu, page, key);
        this.values = values;
        this.keys = keys;
        this.taker = taker;
        texts = new String[values.size()];
    }

    /**
     * Create a row whose texts are the same in every language.
     * 
     * @param menu The menu.
     * @param page The name of its page.
     * @param key The key of its text.
     * @param values The names of the values.
     * @param names Their texts.
     * @param taker What takes a new value.
     */
    ChoiceRow(Menu menu, String page, String key, List<String> values, List<String> names, Consumer<String> taker)
    {
        this(menu, page, key, values, (UnaryOperator<String>) null, taker);
        names.toArray(texts);
    }

    /**
     * Set the value, the first one if it is unknown.
     * 
     * @param value The name of the value.
     */
    void setValue(String value)
    {
        rank = Math.max(0, values.indexOf(value));
    }

    @Override
    void translate(StringTable strings)
    {
        super.translate(strings);
        for (int i = 0; i < texts.length && keys != null; i++)
        {
            texts[i] = strings.get(keys.apply(values.get(i)));
        }
    }

    @Override
    void renderValue(WidgetCanvas canvas, MenuPanel panel, boolean focused)
    {
        panel.renderValue(canvas.getCommands(), texts[rank], getX(), getY(), getWidth(), getHeight());
        if (focused)
        {
            panel.renderArrows(canvas.getCommands(), texts[rank], getX(), getY(), getWidth(), getHeight());
        }
    }

    @Override
    protected void onActivate()
    {
        step(1);
    }

    @Override
    protected boolean onShift(Direction direction, boolean pressed)
    {
        if (pressed)
        {
            step(direction == Direction.LEFT ? values.size() - 1 : 1);
        }
        return true;
    }

    /**
     * Go to another value.
     * 
     * @param count How many values further it is.
     */
    private void step(int count)
    {
        rank = (rank + count) % values.size();
        tellChanged();
        taker.accept(values.get(rank));
    }
}
