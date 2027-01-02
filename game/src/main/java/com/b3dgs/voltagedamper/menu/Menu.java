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

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;
import com.b3dgs.voltagedamper.audio.Cue;
import com.b3dgs.voltagedamper.save.Settings;
import com.b3dgs.voltagedamper.strings.Strings;
import com.b3dgs.voltagedamper.view.MenuPanel;

/**
 * The menus, one page at a time over the board: the title, with the next match and the options, and the pause, with
 * the options too. They are played with the keys, a gamepad, the mouse or a finger.
 */
public final class Menu implements AutoCloseable
{
    /** The boards, in the order of the menu. */
    public static final List<String> BOARDS = List.of("console", "radio");
    /** Key of the row that opens the page of the next match. */
    public static final String PLAY = "menu.play";
    /** Key of the page of the options, and of the rows that open it. */
    public static final String OPTIONS = "menu.options";
    /** Key of the row that ends the game. */
    public static final String QUIT = "menu.quit";
    /** Key of the page of the next match. */
    public static final String MATCH = "menu.match";
    /** Key of the board. */
    public static final String BOARD = "menu.board";
    /** Key of the theme of the colors. */
    public static final String COLORS = "menu.colors";
    /** Key of the row that starts the match. */
    public static final String START = "menu.start";
    /** Key of the rows that go back. */
    public static final String BACK = "menu.back";
    /** Key of the volume of the music. */
    public static final String MUSIC = "menu.music";
    /** Key of the volume of the sounds. */
    public static final String SOUNDS = "menu.sounds";
    /** Key of the language. */
    public static final String LANGUAGE = "menu.language";
    /** Key of the effects over the screen. */
    public static final String FILTERS = "menu.filters";
    /** Key of what is shown. */
    public static final String ON = "menu.on";
    /** Key of what is not. */
    public static final String OFF = "menu.off";
    /** Key of the page of the pause. */
    public static final String PAUSE = "menu.pause";
    /** Key of the row that goes on with the match. */
    public static final String RESUME = "menu.resume";
    /** Key of the row that starts the match again. */
    public static final String RESTART = "menu.restart";
    /** Key of the row that leaves the match. */
    public static final String LEAVE = "menu.leave";

    /** Height of the letters of the name of the game, in reference pixels. */
    private static final double NAME = 64.0;
    /** Height of the letters of the name of a page, in reference pixels. */
    private static final double HEADING = 30.0;

    /** What the menus ask. */
    private final MenuHost host;
    /** What the widgets draw with, which shows nothing. */
    private final SheetGroup pictures;
    /** The widgets. */
    private final UiScreen screen;
    /** The devices, as the widgets read them. */
    private final UiInput pointer = new UiInput();
    /** The rows that change what the player chose. */
    private final Choices choices;
    /** The page of the title. */
    private final Sheet title;
    /** The page of the next match. */
    private final Sheet matchSheet;
    /** The page of the options. */
    private final Sheet optionsSheet;
    /** The page of the pause. */
    private final Sheet pauseSheet;
    /** The pages. */
    private final List<Sheet> pages;
    /** What draws the menus. */
    private MenuPanel panel;
    /** The page shown, <code>null</code> for none. */
    private Sheet shown;
    /** <code>true</code> over a match that is stopped, <code>false</code> under the title. */
    private boolean stopped;
    /** <code>true</code> if a row was activated in this step. */
    private boolean activated;
    /** The width of the frame, in pixels. */
    private int frameWidth;
    /** The height of the frame, in pixels. */
    private int frameHeight;

    /**
     * Create the menus, closed.
     * 
     * @param resources The game resources.
     * @param store The store of the renderer.
     * @param host What the menus ask.
     * @param colors The names of the themes.
     * @param closable <code>true</code> if the player can end the game from the title.
     */
    public Menu(Resources resources, TextureStore store, MenuHost host, List<String> colors, boolean closable)
    {
        super();
        this.host = host;
        final ImageCache cache = new ImageCache(resources, store);
        pictures = new SheetGroup(cache);
        screen = new UiScreen(Widgets.createTheme(pictures), cache, store);
        screen.setListener(new Listener());
        choices = new Choices(this, host, resources, colors);
        title = new Sheet(this, screen, Strings.TITLE, NAME);
        matchSheet = new Sheet(this, screen, MATCH, HEADING);
        optionsSheet = new Sheet(this, screen, OPTIONS, HEADING);
        pauseSheet = new Sheet(this, screen, PAUSE, HEADING);
        pages = List.of(title, matchSheet, optionsSheet, pauseSheet);
        fill(closable);
    }

    /**
     * Add their rows to the pages.
     * 
     * @param closable <code>true</code> if the player can end the game from the title.
     */
    private void fill(boolean closable)
    {
        title.add(PLAY, () -> screen.open(matchSheet.getPage()));
        title.add(OPTIONS, () -> screen.open(optionsSheet.getPage()));
        if (closable)
        {
            title.add(QUIT, host::quit);
        }
        choices.addMatch(matchSheet);
        matchSheet.add(START, () -> leaveFor(host::play));
        matchSheet.add(BACK, screen::closePage);
        choices.addOptions(optionsSheet);
        optionsSheet.add(BACK, screen::closePage);
        pauseSheet.add(RESUME, () -> leaveFor(host::resume));
        pauseSheet.add(OPTIONS, () -> screen.open(optionsSheet.getPage()));
        pauseSheet.add(RESTART, () -> leaveFor(host::restart));
        pauseSheet.add(LEAVE, () -> leaveFor(host::leave));
    }

    /**
     * Take what draws the menus and the texts, after a change of the theme or of the language.
     * 
     * @param painter What draws the menus.
     * @param strings The texts.
     */
    public void dress(MenuPanel painter, StringTable strings)
    {
        panel = painter;
        for (final Sheet page : pages)
        {
            page.translate(strings);
        }
    }

    /**
     * Show what the player chose.
     * 
     * @param chosen What it chose.
     * @param spoken The language of the texts, since the settings can leave it to the system.
     */
    public void setSettings(Settings chosen, String spoken)
    {
        choices.set(chosen, spoken);
    }

    /**
     * Lay the pages out for a frame.
     * 
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     */
    public void resize(int width, int height)
    {
        frameWidth = width;
        frameHeight = height;
        for (final Sheet page : pages)
        {
            page.resize(width, height);
        }
    }

    /**
     * Open the title.
     */
    public void openTitle()
    {
        open(title);
    }

    /**
     * Open the pause.
     */
    public void openPause()
    {
        open(pauseSheet);
    }

    /**
     * Close the menus.
     */
    public void hide()
    {
        while (screen.getPage() != null)
        {
            screen.closePage();
        }
        shown = null;
    }

    /**
     * Check if a page is shown.
     * 
     * @return <code>true</code> if one is.
     */
    public boolean isOpen()
    {
        return shown != null;
    }

    /**
     * Get the key of the name of the page shown.
     * 
     * @return The key, {@link Strings#TITLE} for the title, empty for none.
     */
    public String getHeading()
    {
        return shown == null ? "" : shown.getHeading();
    }

    /**
     * Get what draws the menus.
     * 
     * @return What draws them.
     */
    MenuPanel getPanel()
    {
        return panel;
    }

    /**
     * Give the devices to the menus for one fixed step.
     * 
     * @param input The state of the actions.
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(InputState input, double stepSeconds)
    {
        if (shown != null)
        {
            activated = false;
            Widgets.ACTIONS.fill(input, pointer, !input.isPointerTouching(0));
            screen.update(pointer, stepSeconds);
            follow();
        }
    }

    /**
     * Follow the page the player went to.
     */
    private void follow()
    {
        final Sheet before = shown;
        for (final Sheet page : pages)
        {
            if (before != null && page.getPage() == screen.getPage())
            {
                shown = page;
            }
        }
        if (shown != before && !activated)
        {
            host.play(Cue.BACK);
        }
    }

    /**
     * Add the page shown to the commands, which have no viewport.
     * 
     * @param commands The commands of the frame.
     */
    public void render(CommandBuffer commands)
    {
        if (shown != null)
        {
            if (stopped)
            {
                panel.renderVeil(commands, frameWidth, frameHeight);
            }
            else
            {
                panel.renderTitleVeil(commands, frameWidth, frameHeight);
            }
            shown.render(commands, panel);
            screen.render(commands, MenuPanel.LAYER_ROWS);
        }
    }

    /**
     * Release what the menus hold.
     */
    @Override
    public void close()
    {
        shown = null;
        screen.close();
        pictures.release();
    }

    /**
     * Open a page alone.
     * 
     * @param page The page.
     */
    private void open(Sheet page)
    {
        hide();
        screen.open(page.getPage());
        page.getPage().setFocus(page.getPage().getWidgets().get(0));
        shown = page;
        stopped = page == pauseSheet;
    }

    /**
     * Close the menus, then do something.
     * 
     * @param action What is done.
     */
    private void leaveFor(Runnable action)
    {
        hide();
        action.run();
    }

    /**
     * Hears what the player does with the rows.
     */
    private final class Listener implements UiListener
    {
        /**
         * Create the listener.
         */
        private Listener()
        {
            super();
        }

        @Override
        public void onFocused(Widget widget)
        {
            host.play(Cue.FOCUS);
        }

        @Override
        public void onActivated(Widget widget)
        {
            activated = true;
            host.play(Cue.CHOOSE);
        }

        @Override
        public void onChanged(Widget widget)
        {
            host.play(Cue.FOCUS);
        }

        @Override
        public void onBack(Page page)
        {
            if (shown == pauseSheet)
            {
                host.play(Cue.BACK);
                leaveFor(host::resume);
            }
        }
    }
}
