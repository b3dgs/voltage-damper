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

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.voltagedamper.roster.Buildable;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.strings.Strings;

/**
 * The lines of a tip that do not change.
 * 
 * @param name The name.
 * @param role What it does.
 * @param facts Its current and its time, <code>null</code> for none.
 */
record TipText(String name, String role, String facts)
{
    /** Milliamperes in a tenth of an ampere. */
    private static final int TENTH = 100;
    /** Tenths in a whole. */
    private static final int TEN = 10;
    /** What stands between two facts. */
    private static final String SPACE = "   ";

    /**
     * Create the lines of a button of the interface.
     * 
     * @param strings The texts.
     * @param button The button.
     * @return The lines.
     */
    static TipText of(StringTable strings, HudButton button)
    {
        return new TipText(strings.get(Strings.getButtonKey(button.getText())),
                           strings.get(Strings.getTipKey(button.getText())),
                           null);
    }

    /**
     * Create the lines of what can be ordered.
     * 
     * @param strings The texts.
     * @param kind What is ordered.
     * @return The lines.
     */
    static TipText of(StringTable strings, Buildable kind)
    {
        final StringBuilder facts = new StringBuilder();
        final int supply = kind instanceof final ComponentKind component ? component.getSupply() : 0;
        if (supply > 0)
        {
            strings.append(facts, Strings.GIVES, getAmperes(supply)).append(SPACE);
        }
        if (kind.getDraw() > 0)
        {
            strings.append(facts, Strings.DRAWS, getAmperes(kind.getDraw())).append(SPACE);
        }
        final boolean made = kind.getCost() > 0;
        if (made)
        {
            strings.append(facts, Strings.TAKES, String.valueOf(Math.round(kind.getTime())));
        }
        return new TipText(strings.get(Strings.getPartKey(kind.getPart())),
                           strings.get(Strings.getRoleKey(kind.getPart())),
                           made ? facts.toString() : null);
    }

    /**
     * Write a current as the counters do, with its tenths after a point.
     * 
     * @param current The current in milliamperes.
     * @return The current in amperes.
     */
    private static String getAmperes(int current)
    {
        final int tenths = current / TENTH;
        final String whole = String.valueOf(tenths / TEN);
        return tenths % TEN == 0 ? whole : whole + "." + tenths % TEN;
    }
}
