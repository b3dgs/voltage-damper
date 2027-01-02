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
package com.b3dgs.voltagedamper.strings;

import java.util.List;

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StringTableLoader;

/**
 * The texts the player sees, one strings file per language in the folder {@value #FOLDER} of the game resources.
 */
public final class Strings
{
    /** Key of the game title. */
    public static final String TITLE = "game.title";
    /** The reference language: every other file has its keys and placeholders. */
    public static final String REFERENCE = "en";
    /** The languages of the game, the reference first. */
    public static final List<String> LANGUAGES = List.of(REFERENCE, "fr", "es", "de", "pt", "it");
    /** Key of the name of the copper. */
    public static final String COPPER = "hud.copper";
    /** Key of the name of the current. */
    public static final String CURRENT = "hud.current";
    /** Key of the overload. */
    public static final String OVERLOAD = "hud.overload";
    /** Key of the reset. */
    public static final String RESET = "hud.reset";
    /** Start of the key of what the interface tells the player about a place of the board. */
    private static final String HINT = "hint.";
    /** Key of the victory of the player. */
    public static final String VICTORY = "match.victory";
    /** Key of its defeat. */
    public static final String DEFEAT = "match.defeat";
    /** Key of how to play again. */
    public static final String AGAIN = "match.again";
    /** Key of the name of a language, in itself. */
    public static final String LANGUAGE = "language.name";
    /** Start of the key of the name of a component or of a unit. */
    private static final String PART = "part.";
    /** Start of the key of what one of them is for. */
    private static final String ROLE = "role.";
    /** Start of the key of the name of a board. */
    private static final String BOARD = "board.";
    /** Start of the key of the name of a theme. */
    private static final String THEME = "theme.";
    /** Key of the current something gives. */
    public static final String GIVES = "tip.gives";
    /** Key of the current something draws. */
    public static final String DRAWS = "tip.draws";
    /** Key of the time something takes. */
    public static final String TAKES = "tip.takes";
    /** Start of the key of the name of a button of the interface. */
    private static final String BUTTON = "button.";
    /** Start of the key of what such a button does. */
    private static final String TIP = "tip.";
    /** Start of the key of why an order is refused. */
    private static final String REFUSAL = "refusal.";
    /** Key of why nothing can be reset yet. */
    public static final String DARK = REFUSAL + "dark";
    /** Key of why no army can be selected. */
    public static final String UNARMED = REFUSAL + "unarmed";
    /** Key of the automatic mode of the Smelters. */
    public static final String AUTOMATIC = "mode.automatic";
    /** Key of their manual mode. */
    public static final String MANUAL = "mode.manual";
    /** Folder of the strings files in the game resources. */
    public static final String FOLDER = "strings";

    /**
     * Get the key of the strings file of a language.
     * 
     * @param language The language code.
     * @return The resource key.
     */
    public static ResourceKey key(String language)
    {
        return new ResourceKey(FOLDER + "/" + language + ".json");
    }

    /**
     * Get the key of the name of a component or of a unit.
     * 
     * @param part The name of its picture.
     * @return The key of the text.
     */
    public static String getPartKey(String part)
    {
        return PART + part;
    }

    /**
     * Get the key of what a component or a unit is for, or an order in the ring.
     * 
     * @param part The name of its picture.
     * @return The key of the text.
     */
    public static String getRoleKey(String part)
    {
        return ROLE + part;
    }

    /**
     * Get the key of the name of a board.
     * 
     * @param board The name of its file.
     * @return The key.
     */
    public static String getBoardKey(String board)
    {
        return BOARD + board;
    }

    /**
     * Get the key of the name of a theme.
     * 
     * @param theme The name in the file of the themes.
     * @return The key.
     */
    public static String getThemeKey(String theme)
    {
        return THEME + theme;
    }

    /**
     * Get the key of what the interface tells the player about a place of the board.
     * 
     * @param name The name of the hint.
     * @return The key of the text.
     */
    public static String getHintKey(String name)
    {
        return HINT + name;
    }

    /**
     * Get the key of the name of a button of the interface.
     * 
     * @param button The end of the key.
     * @return The key of the text.
     */
    public static String getButtonKey(String button)
    {
        return BUTTON + button;
    }

    /**
     * Get the key of what a button of the interface does.
     * 
     * @param button The end of the key.
     * @return The key of the text.
     */
    public static String getTipKey(String button)
    {
        return TIP + button;
    }

    /**
     * Get the key of why an order is refused.
     * 
     * @param refusal The end of the key.
     * @return The key of the text.
     */
    public static String getRefusalKey(String refusal)
    {
        return REFUSAL + refusal;
    }

    /**
     * Load the texts of a language, the missing ones read from the reference language.
     * 
     * @param resources The game resources.
     * @param language The language code, the reference language when the game has no file for it.
     * @return The texts.
     * @throws com.b3dgs.lionengine.DefinitionException If a file is invalid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file cannot be read.
     */
    public static StringTable load(Resources resources, String language)
    {
        return new StringTableLoader(resources).load(FOLDER, REFERENCE, language);
    }

    /**
     * Private constructor.
     */
    private Strings()
    {
        throw new UnsupportedOperationException();
    }
}
