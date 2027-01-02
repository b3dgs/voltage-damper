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
package com.b3dgs.voltagedamper.board;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;

/**
 * Reads what a match starts with from a board file: the sources of power and the units in place, none of them when the
 * file has no such member.
 */
final class StartLoader
{
    /** Member of the file: sources. */
    private static final String KEY_SOURCES = "sources";
    /** Member of the file: units. */
    private static final String KEY_UNITS = "units";
    /** Member of a unit: whose it is, the player's without it. */
    private static final String KEY_SIDE = "side";
    /** Member of a source or a unit: its horizontal place. */
    private static final String KEY_X = "x";
    /** Member of a source or a unit: its vertical place. */
    private static final String KEY_Y = "y";

    /**
     * Read the sources.
     * 
     * @param root The file.
     * @return The sources.
     */
    static List<Source> readSources(JsonObject root)
    {
        final List<Source> sources = new ArrayList<>();
        if (root.has(KEY_SOURCES))
        {
            final JsonArray values = root.get(KEY_SOURCES).asArray();
            for (int i = 0; i < values.size(); i++)
            {
                final JsonObject value = values.get(i).asObject();
                sources.add(new Source(value.get("id").asString(),
                                       value.get(KEY_X).asDouble(),
                                       value.get(KEY_Y).asDouble()));
            }
        }
        return sources;
    }

    /**
     * Read the units in place at the start.
     * 
     * @param root The file.
     * @return The units.
     */
    static List<UnitStart> readUnits(JsonObject root)
    {
        final List<UnitStart> units = new ArrayList<>();
        if (root.has(KEY_UNITS))
        {
            final JsonArray values = root.get(KEY_UNITS).asArray();
            for (int i = 0; i < values.size(); i++)
            {
                final JsonObject value = values.get(i).asObject();
                units.add(new UnitStart(value.get("kind").asString(),
                                        value.has(KEY_SIDE) ? Side.of(value.get(KEY_SIDE).asString()) : Side.PLAYER,
                                        value.get(KEY_X).asInt(),
                                        value.get(KEY_Y).asInt()));
            }
        }
        return units;
    }

    /**
     * Read where the board is humid and lit.
     * 
     * @param root The board.
     * @return The state of the board at rest.
     */
    static Ambience readAmbience(JsonObject root)
    {
        return new Ambience(readZones(root, "humid"), readZones(root, "lit"));
    }

    /**
     * Read some zones.
     * 
     * @param root The board.
     * @param key The key of the zones.
     * @return The zones, none without the key.
     */
    private static List<Zone> readZones(JsonObject root, String key)
    {
        final List<Zone> zones = new ArrayList<>();
        if (root.has(key))
        {
            final JsonArray values = root.get(key).asArray();
            for (int i = 0; i < values.size(); i++)
            {
                final JsonObject value = values.get(i).asObject();
                zones.add(new Zone(value.get(KEY_X).asDouble(),
                                   value.get(KEY_Y).asDouble(),
                                   value.get("radius").asDouble()));
            }
        }
        return zones;
    }

    /**
     * Private constructor.
     */
    private StartLoader()
    {
        throw new UnsupportedOperationException();
    }
}
