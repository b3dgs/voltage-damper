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
package com.b3dgs.voltagedamper.save;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.FormatHeader;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.SaveCodec;

/**
 * The file of the settings. A member that is missing or wrong takes its default, and the others are kept.
 */
public final class SettingsCodec implements SaveCodec<Settings>
{
    /** The file, in the folder of the saves. */
    public static final ResourceKey FILE = new ResourceKey("settings.json");
    /** The format of the file. */
    public static final String FORMAT = "game.settings";
    /** The version of the format. */
    public static final int VERSION = 1;
    /** The members of the file. */
    private static final Schema SCHEMA = new Schema();
    /** The format and the version. */
    private static final FormatHeader HEADER = SCHEMA.header(FORMAT, VERSION);
    /** The board. */
    private static final Parameter<String> BOARD = SCHEMA.text("board").description("Name of the board.").required();
    /** The theme. */
    private static final Parameter<String> THEME = SCHEMA.text("theme").description("Name of the theme.").required();
    /** The language. */
    private static final Parameter<String> LANGUAGE = SCHEMA.text("language")
                                                            .description("Language, empty for the system.")
                                                            .required();
    /** The volume of the music. */
    private static final Parameter<Integer> MUSIC = SCHEMA.integer("music")
                                                          .description("Volume of the music.")
                                                          .min(0)
                                                          .max(Settings.VOLUMES)
                                                          .required();
    /** The volume of the sounds. */
    private static final Parameter<Integer> EFFECTS = SCHEMA.integer("effects")
                                                            .description("Volume of the sounds.")
                                                            .min(0)
                                                            .max(Settings.VOLUMES)
                                                            .required();
    /** The effects over the whole screen. */
    private static final Parameter<Boolean> FILTERS = SCHEMA.bool("filters")
                                                            .description("Effects over the whole screen.")
                                                            .required();

    /** The mode of the Smelters. */
    private static final Parameter<Boolean> SMELTERS = SCHEMA.bool("smelters")
                                                             .description("Smelters that find copper by themselves.")
                                                             .required();

    /** The log of the game. */
    private final Log log;
    /** The writer, reused. */
    private final JsonWriter writer = new JsonWriter();

    /**
     * Create the codec.
     * 
     * @param log The log of the game.
     */
    public SettingsCodec(Log log)
    {
        super();
        this.log = log;
    }

    @Override
    public Settings decode(ResourceKey key, byte[] data)
    {
        final Configuration file = new Configuration(new JsonReader().read(data, key.path()).asObject());
        HEADER.read(file);
        final Settings defaults = Settings.DEFAULTS;
        return new Settings(BOARD.readOr(file, defaults.board(), log),
                            THEME.readOr(file, defaults.theme(), log),
                            LANGUAGE.readOr(file, defaults.language(), log),
                            MUSIC.readOr(file, defaults.music(), log).intValue(),
                            EFFECTS.readOr(file, defaults.effects(), log).intValue(),
                            FILTERS.readOr(file, defaults.filters(), log).booleanValue(),
                            SMELTERS.readOr(file, defaults.automatic(), log).booleanValue());
    }

    @Override
    public byte[] encode(Settings value)
    {
        writer.reset();
        writer.beginObject().name(Configuration.FORMAT).value(FORMAT).name(Configuration.VERSION).value(VERSION);
        BOARD.write(writer, value.board());
        THEME.write(writer, value.theme());
        LANGUAGE.write(writer, value.language());
        MUSIC.write(writer, value.music());
        EFFECTS.write(writer, value.effects());
        FILTERS.write(writer, value.filters());
        SMELTERS.write(writer, value.automatic());
        return writer.endObject().toBytes();
    }
}
