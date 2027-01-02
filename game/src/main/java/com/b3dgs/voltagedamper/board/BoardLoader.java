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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Reads a board from its file {@code boards/<name>.json} of the game resources, of the format {@value #FORMAT}.
 */
public final class BoardLoader
{
    /** The format of a board file. */
    public static final String FORMAT = "game.board";
    /** The version of the format. */
    public static final int VERSION = 1;
    /** Folder of the boards in the game resources. */
    public static final String FOLDER = "boards";
    /** Member of the file: format. */
    private static final String KEY_FORMAT = "format";
    /** Member of the file: id. */
    private static final String KEY_ID = "id";
    /** Member of the file: footprint. */
    private static final String KEY_FOOTPRINT = "footprint";
    /** Member of the file: width. */
    private static final String KEY_WIDTH = "width";
    /** Member of the file: size. */
    private static final String KEY_SIZE = "size";
    /** Member of the file: turned. */
    private static final String KEY_TURNED = "turned";
    /** Member of the file: points. */
    private static final String KEY_POINTS = "points";
    /** Member of a component: whose it is. */
    private static final String KEY_SIDE = "side";
    /** Member of a component: the copper in it. */
    private static final String KEY_COPPER = "copper";

    /**
     * Get the key of a board file.
     * 
     * @param name The name of the board.
     * @return The resource key.
     */
    public static ResourceKey key(String name)
    {
        return new ResourceKey(FOLDER + "/" + name + ".json");
    }

    /**
     * Load a board.
     * 
     * @param resources The game resources.
     * @param name The name of the board.
     * @return The board.
     * @throws DefinitionException If the file is invalid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the file cannot be read.
     */
    public static Board load(Resources resources, String name)
    {
        final JsonObject root = resources.readJson(key(name), new JsonReader()).asObject();
        if (!FORMAT.equals(root.get(KEY_FORMAT).asString()) || root.get("version").asInt() != VERSION)
        {
            throw new DefinitionException("Not a " + FORMAT + " of version " + VERSION, root, name, KEY_FORMAT);
        }
        final Map<String, Footprint> byId = new HashMap<>();
        final List<Footprint> footprints = new ArrayList<>();
        final JsonArray footprintValues = root.get("footprints").asArray();
        for (int i = 0; i < footprintValues.size(); i++)
        {
            final Footprint footprint = readFootprint(footprintValues.get(i).asObject());
            if (byId.put(footprint.id(), footprint) != null)
            {
                throw new DefinitionException("Footprint declared twice",
                                              footprintValues.get(i),
                                              footprint.id(),
                                              KEY_ID);
            }
            footprints.add(footprint);
        }
        final List<Trace> traces = new ArrayList<>();
        final JsonArray traceValues = root.get("traces").asArray();
        for (int i = 0; i < traceValues.size(); i++)
        {
            traces.add(readTrace(traceValues.get(i).asObject()));
        }
        final List<Placement> placements = new ArrayList<>();
        final JsonArray partValues = root.get("parts").asArray();
        for (int i = 0; i < partValues.size(); i++)
        {
            final JsonObject part = partValues.get(i).asObject();
            final Footprint footprint = byId.get(part.get(KEY_FOOTPRINT).asString());
            if (footprint == null)
            {
                throw new DefinitionException("Unknown footprint",
                                              part,
                                              part.get(KEY_FOOTPRINT).asString(),
                                              KEY_FOOTPRINT);
            }
            placements.add(new Placement(footprint,
                                         part.get("part").asString(),
                                         part.has(KEY_SIDE) ? Side.of(part.get(KEY_SIDE).asString()) : null,
                                         part.has(KEY_COPPER) ? part.get(KEY_COPPER).asInt() : 0));
        }
        return new Board(root.get("name").asString(),
                         root.get(KEY_WIDTH).asInt(),
                         root.get("height").asInt(),
                         footprints,
                         traces,
                         placements,
                         StartLoader.readSources(root),
                         StartLoader.readUnits(root),
                         StartLoader.readAmbience(root));
    }

    /**
     * Read a footprint.
     * 
     * @param value Its value in the file.
     * @return The footprint.
     * @throws DefinitionException If its size is unknown.
     */
    private static Footprint readFootprint(JsonObject value)
    {
        final String size = value.get(KEY_SIZE).asString();
        final FootprintSize taken = switch (size)
        {
            case "small" -> FootprintSize.SMALL;
            case "medium" -> FootprintSize.MEDIUM;
            case "large" -> FootprintSize.LARGE;
            default -> throw new DefinitionException("Unknown footprint size: " + size,
                                                     value,
                                                     value.get(KEY_ID).asString(),
                                                     KEY_SIZE);
        };
        final boolean turned = value.has(KEY_TURNED) && value.get(KEY_TURNED).asBoolean();
        return new Footprint(value.get(KEY_ID).asString(),
                             value.get("x").asInt(),
                             value.get("y").asInt(),
                             taken,
                             turned);
    }

    /**
     * Read a trace.
     * 
     * @param value Its value in the file.
     * @return The trace.
     * @throws DefinitionException If it has fewer than two points.
     */
    private static Trace readTrace(JsonObject value)
    {
        final JsonArray values = value.get(KEY_POINTS).asArray();
        if (values.size() < Trace.MIN_VALUES || values.size() % 2 != 0)
        {
            throw new DefinitionException("A trace has two points at least, x then y of each one",
                                          values,
                                          "trace",
                                          KEY_POINTS);
        }
        final double[] points = new double[values.size()];
        for (int i = 0; i < points.length; i++)
        {
            points[i] = values.get(i).asDouble();
        }
        return new Trace(value.get(KEY_WIDTH).asDouble(), points);
    }

    /**
     * Private constructor.
     */
    private BoardLoader()
    {
        throw new UnsupportedOperationException();
    }
}
