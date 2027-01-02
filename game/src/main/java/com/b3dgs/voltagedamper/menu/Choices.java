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

import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.voltagedamper.save.Settings;
import com.b3dgs.voltagedamper.strings.Strings;

/**
 * The rows that show and change what the player chose. A change is told to the game at once.
 */
final class Choices
{
    /** The menu. */
    private final Menu menu;
    /** What takes the changes. */
    private final MenuHost host;
    /** The names of the themes of the colors. */
    private final List<String> colors;
    /** The board. */
    private final ChoiceRow boards;
    /** The theme, on each page that has it. */
    private final List<ChoiceRow> themes = new ArrayList<>();
    /** The volume of the music. */
    private final LevelRow music;
    /** The volume of the sounds. */
    private final LevelRow sounds;
    /** The language. */
    private final ChoiceRow language;
    /** The effects over the screen. */
    private final ChoiceRow filters;
    /** What the player chose. */
    private Settings settings = Settings.DEFAULTS;

    /**
     * Create the rows.
     * 
     * @param menu The menu.
     * @param host What takes the changes.
     * @param resources The game resources.
     * @param colors The names of the themes.
     */
    Choices(Menu menu, MenuHost host, Resources resources, List<String> colors)
    {
        super();
        this.menu = menu;
        this.host = host;
        this.colors = colors;
        boards = new ChoiceRow(menu,
                               Menu.MATCH,
                               Menu.BOARD,
                               Menu.BOARDS,
                               Strings::getBoardKey,
                               value -> change(settings.withBoard(value)));
        music = new LevelRow(menu, Menu.OPTIONS, Menu.MUSIC, value -> change(settings.withMusic(value)));
        sounds = new LevelRow(menu, Menu.OPTIONS, Menu.SOUNDS, value -> change(settings.withEffects(value)));
        final List<String> names = new ArrayList<>();
        for (final String code : Strings.LANGUAGES)
        {
            names.add(Strings.load(resources, code).get(Strings.LANGUAGE));
        }
        language = new ChoiceRow(menu,
                                 Menu.OPTIONS,
                                 Menu.LANGUAGE,
                                 Strings.LANGUAGES,
                                 names,
                                 value -> change(settings.withLanguage(value)));
        filters = new ChoiceRow(menu,
                                Menu.OPTIONS,
                                Menu.FILTERS,
                                List.of(Menu.ON, Menu.OFF),
                                value -> value,
                                value -> change(settings.withFilters(Menu.ON.equals(value))));
    }

    /**
     * Add the rows of the next match to its page.
     * 
     * @param sheet The page.
     */
    void addMatch(Sheet sheet)
    {
        sheet.add(boards);
        addColors(sheet);
    }

    /**
     * Add the rows of the options to their page.
     * 
     * @param sheet The page.
     */
    void addOptions(Sheet sheet)
    {
        sheet.add(music);
        sheet.add(sounds);
        sheet.add(language);
        addColors(sheet);
        sheet.add(filters);
    }

    /**
     * Show what the player chose.
     * 
     * @param chosen What it chose.
     * @param spoken The language of the texts, since the settings can leave it to the system.
     */
    void set(Settings chosen, String spoken)
    {
        settings = chosen;
        boards.setValue(chosen.board());
        for (final ChoiceRow row : themes)
        {
            row.setValue(chosen.theme());
        }
        music.setValue(chosen.music());
        sounds.setValue(chosen.effects());
        language.setValue(spoken);
        filters.setValue(chosen.filters() ? Menu.ON : Menu.OFF);
    }

    /**
     * Add the theme of the colors to a page.
     * 
     * @param sheet The page.
     */
    private void addColors(Sheet sheet)
    {
        final ChoiceRow row = new ChoiceRow(menu,
                                            sheet.getHeading(),
                                            Menu.COLORS,
                                            colors,
                                            Strings::getThemeKey,
                                            value -> change(settings.withTheme(value)));
        themes.add(row);
        sheet.add(row);
    }

    /**
     * Take a choice of the player.
     * 
     * @param chosen What it chose.
     */
    private void change(Settings chosen)
    {
        settings = chosen;
        host.apply(chosen);
    }
}
