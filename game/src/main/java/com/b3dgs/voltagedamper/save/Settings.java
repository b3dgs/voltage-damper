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

/**
 * What the player chose in the menus. A name the game does not have, from another version of it, is kept as it is: who
 * reads it takes its own default.
 * 
 * @param board The name of the board of the next match.
 * @param theme The name of the theme of the colors.
 * @param language The language of the texts, empty for the one of the system.
 * @param music The volume of the music, from 0 to {@link #VOLUMES}.
 * @param effects The volume of the sounds, from 0 to {@link #VOLUMES}.
 * @param filters <code>true</code> for the effects over the whole screen.
 * @param automatic <code>true</code> if the Smelters of the player find copper by themselves.
 */
public record Settings(String board,
                       String theme,
                       String language,
                       int music,
                       int effects,
                       boolean filters,
                       boolean automatic)
{
    /** The highest volume. */
    public static final int VOLUMES = 10;
    /** What a first launch starts with. */
    public static final Settings DEFAULTS = new Settings("console", "green", "", 7, 8, true, true);

    /**
     * Change the board.
     * 
     * @param value The name of the board.
     * @return The settings with it.
     */
    public Settings withBoard(String value)
    {
        return new Settings(value, theme, language, music, effects, filters, automatic);
    }

    /**
     * Change the theme of the colors.
     * 
     * @param value The name of the theme.
     * @return The settings with it.
     */
    public Settings withTheme(String value)
    {
        return new Settings(board, value, language, music, effects, filters, automatic);
    }

    /**
     * Change the language of the texts.
     * 
     * @param value The language.
     * @return The settings with it.
     */
    public Settings withLanguage(String value)
    {
        return new Settings(board, theme, value, music, effects, filters, automatic);
    }

    /**
     * Change the volume of the music.
     * 
     * @param value The volume.
     * @return The settings with it.
     */
    public Settings withMusic(int value)
    {
        return new Settings(board, theme, language, value, effects, filters, automatic);
    }

    /**
     * Change the volume of the sounds.
     * 
     * @param value The volume.
     * @return The settings with it.
     */
    public Settings withEffects(int value)
    {
        return new Settings(board, theme, language, music, value, filters, automatic);
    }

    /**
     * Change whether the effects over the whole screen show.
     * 
     * @param value <code>true</code> if they show.
     * @return The settings with it.
     */
    public Settings withFilters(boolean value)
    {
        return new Settings(board, theme, language, music, effects, value, automatic);
    }

    /**
     * Change whether the Smelters of the player find copper by themselves.
     * 
     * @param value <code>true</code> if they do.
     * @return The settings with it.
     */
    public Settings withAutomatic(boolean value)
    {
        return new Settings(board, theme, language, music, effects, filters, value);
    }
}
