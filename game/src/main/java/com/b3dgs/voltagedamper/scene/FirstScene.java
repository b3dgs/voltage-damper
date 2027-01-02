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
package com.b3dgs.voltagedamper.scene;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.platform.LogicalSize;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.voltagedamper.audio.Cue;
import com.b3dgs.voltagedamper.audio.Soundscape;
import com.b3dgs.voltagedamper.board.Pulses;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.effect.Shaders;
import com.b3dgs.voltagedamper.input.Controls;
import com.b3dgs.voltagedamper.menu.Menu;
import com.b3dgs.voltagedamper.menu.MenuHost;
import com.b3dgs.voltagedamper.save.Settings;
import com.b3dgs.voltagedamper.save.SettingsFile;
import com.b3dgs.voltagedamper.strings.Strings;
import com.b3dgs.voltagedamper.view.BoardScreen;
import com.b3dgs.voltagedamper.view.BoardView;
import com.b3dgs.voltagedamper.view.Marks;
import com.b3dgs.voltagedamper.view.Theme;
import com.b3dgs.voltagedamper.view.Themes;
import com.b3dgs.voltagedamper.world.World;

/**
 * The scene of the game: the title over a match of two computers, then the match of the player, which the menu of the
 * pause stops. One pixel of the frame is one pixel of the display, so the board is drawn at its full resolution.
 */
public final class FirstScene implements Scene
{
    /** The platform, whose surface gives the size of the frame. */
    private final Platform platform;
    /** What the launcher gives the game. */
    private final GameContext context;
    /** The commands of the frame. */
    private final CommandBuffer commands;
    /** The store of the renderer. */
    private final TextureStore store;
    /** The shaders of the game. */
    private final Shaders shaders;
    /** The game resources. */
    private final Resources resources;
    /** The controls of the view. */
    private final Controls controls;
    /** The themes of the colors. */
    private final List<Theme> themes;
    /** What the player chose. */
    private final SettingsFile settings;
    /** <code>true</code> if the player can end the game from the title. */
    private final boolean closable;
    /** The board and its match. */
    private Arena arena;
    /** What the board shows, from {@link #enter()} to {@link #exit()}. */
    private BoardScreen screen;
    /** The menus, from {@link #enter()} to {@link #exit()}. */
    private Menu menu;
    /** What the player hears, from {@link #enter()} to {@link #exit()}. */
    private Soundscape sounds;
    /** Number of update steps since the start. */
    private long steps;
    /** Time since the start without the pauses, in seconds. */
    private double time;

    /**
     * Create the scene in its initial state, and give its controls to the launcher.
     * 
     * @param context What the launcher gives the game, its options holding the game resources.
     * @param closable <code>true</code> if the player can end the game from the title.
     * @throws com.b3dgs.lionengine.DefinitionException If the board or the bindings are invalid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the board or the bindings cannot be read.
     */
    public FirstScene(GameContext context, boolean closable)
    {
        super();
        this.context = context;
        this.closable = closable;
        platform = context.getPlatform();
        commands = context.getWiring().getCommands();
        store = context.getRenderer().getTextureStore();
        shaders = Shaders.register(context.getRenderer());
        resources = context.getOptions().shaders();
        themes = Themes.load(resources);
        controls = new Controls(resources);
        settings = new SettingsFile(context.getSaves(), context.getOptions().log());
        arena = createArena(false);
        context.addInput(controls.getInput());
    }

    /**
     * Enter the scene: the frame takes the size of the surface, one pixel of the frame per pixel of the display, and
     * the pictures, the sounds and the menus are loaded.
     */
    @Override
    public void enter()
    {
        platform.setLogicalSize(new LogicalSize(platform.getSurfaceWidth(), platform.getSurfaceHeight()));
        sounds = new Soundscape(resources, context.getAudio());
        final List<String> names = new ArrayList<>();
        for (final Theme theme : themes)
        {
            names.add(theme.name());
        }
        menu = new Menu(resources, store, new Host(), names, closable);
        show();
        listen();
        if (arena.isPlayed())
        {
            menu.openPause();
        }
        else
        {
            menu.openTitle();
        }
    }

    /**
     * Advance the state by one fixed step: the menu, or else the controls and the orders of the player, then the match
     * unless the player stopped it.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    @Override
    public void update(double stepSeconds)
    {
        steps++;
        final boolean paused;
        if (screen == null)
        {
            paused = false;
        }
        else
        {
            fitFrame();
            paused = menu.isOpen() && arena.isPlayed();
            if (menu.isOpen())
            {
                menu.update(controls.getInput(), stepSeconds);
            }
            else
            {
                command(stepSeconds);
            }
            sounds.update(arena.getView(), paused, stepSeconds);
        }
        if (!paused)
        {
            time += stepSeconds;
            arena.update(stepSeconds);
            shaders.update(getWorld().getColony(Side.PLAYER).getBreaker().isTripped() && arena.isPlayed(), stepSeconds);
            if (!arena.isPlayed() && getWorld().getWinner() != null)
            {
                restart();
            }
        }
    }

    /**
     * Give the orders of the player for one fixed step: on the view, on the match, and for what stops or ends it.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    private void command(double stepSeconds)
    {
        controls.update(arena.getView(), screen.getHud(), stepSeconds);
        arena.getMatch().command(arena.getView(), screen.getHud(), stepSeconds);
        final boolean automatic = getWorld().getProspector(Side.PLAYER).isAutomatic();
        if (automatic != settings.get().automatic())
        {
            apply(settings.get().withAutomatic(automatic));
        }
        final boolean leaves = arena.getMatch().getCommander().takeLeave();
        if (arena.getMatch().getCommander().isAgain())
        {
            restart();
        }
        if (controls.takeThemeChange())
        {
            final int next = (themes.indexOf(getTheme()) + 1) % themes.size();
            apply(settings.get().withTheme(themes.get(next).name()));
        }
        if (controls.takePause() || leaves)
        {
            pause();
        }
    }

    /**
     * Draw the current state: the board under its view, then the interface and the menu.
     * 
     * @param alpha The share of a step elapsed since the last update, from 0 to 1.
     * @param unscaledDeltaSeconds The real time since the previous frame, in seconds.
     */
    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        if (screen != null)
        {
            fitFrame();
            screen.render(commands, arena.getView(), arena.getPulses(), getMarks(), shaders, time, arena.isPlayed());
            menu.render(commands);
        }
    }

    /**
     * Leave the scene: release what {@link #enter()} loaded.
     */
    @Override
    public void exit()
    {
        if (screen != null)
        {
            menu.close();
            menu = null;
            sounds.close();
            sounds = null;
            screen.close();
            screen = null;
        }
    }

    /**
     * Start a match of the player on the board of the settings, the menus closed.
     */
    public void play()
    {
        menu.hide();
        arena = createArena(true);
        refresh();
        listen();
    }

    /**
     * Stop the match of the player and open the menu of the pause.
     */
    public void pause()
    {
        sounds.getSpeaker().play(Cue.BACK);
        menu.openPause();
    }

    /**
     * Get the number of update steps since the start.
     * 
     * @return The step count.
     */
    public long getSteps()
    {
        return steps;
    }

    /**
     * Get the simulated time since the start, without the pauses.
     * 
     * @return The time in seconds.
     */
    public double getTime()
    {
        return time;
    }

    /**
     * Get the view of the board.
     * 
     * @return The view.
     */
    public BoardView getView()
    {
        return arena.getView();
    }

    /**
     * Get the controls of the player.
     * 
     * @return The controls.
     */
    public Controls getControls()
    {
        return controls;
    }

    /**
     * Get the menus.
     * 
     * @return The menus, <code>null</code> before {@link #enter()} and after {@link #exit()}.
     */
    public Menu getMenu()
    {
        return menu;
    }

    /**
     * Get what the player chose.
     * 
     * @return The settings.
     */
    public Settings getSettings()
    {
        return settings.get();
    }

    /**
     * Get the current theme: the one of the settings, or the first one if the game does not have it.
     * 
     * @return The theme.
     */
    public Theme getTheme()
    {
        for (final Theme theme : themes)
        {
            if (theme.name().equals(settings.get().theme()))
            {
                return theme;
            }
        }
        return themes.get(0);
    }

    /**
     * Check if the player plays the match, which is stopped while a menu is open.
     * 
     * @return <code>true</code> if it does, <code>false</code> under the title.
     */
    public boolean isPlayed()
    {
        return arena.isPlayed();
    }

    /**
     * Get the match played on the board.
     * 
     * @return The match.
     */
    public World getWorld()
    {
        return arena.getMatch().getWorld();
    }

    /**
     * Get what the player points at.
     * 
     * @return The marks.
     */
    public Marks getMarks()
    {
        return arena.getMatch().getCommander().getMarks();
    }

    /**
     * Get the pulses of current.
     * 
     * @return The pulses.
     */
    public Pulses getPulses()
    {
        return arena.getPulses();
    }

    /**
     * Get the language of the texts.
     * 
     * @return The one of the settings, or the one of the system.
     */
    private String getLanguage()
    {
        final String chosen = settings.get().language();
        return chosen.isEmpty() ? Locale.getDefault().getLanguage() : chosen;
    }

    /**
     * Load the board of the settings, or the first one if the game does not have it.
     * 
     * @param played <code>true</code> if the player plays on it.
     * @return The board and its match.
     */
    private Arena createArena(boolean played)
    {
        final String wanted = settings.get().board();
        final String name = Menu.BOARDS.contains(wanted) ? wanted : Menu.BOARDS.get(0);
        final Arena created = Arena.load(resources, name, controls.getInput(), played);
        prepare(created);
        return created;
    }

    /**
     * Give the Smelters of the player the mode of the settings. A computer gives all their orders.
     * 
     * @param started The board, with a match that starts.
     */
    private void prepare(Arena started)
    {
        final boolean automatic = started.isPlayed() && settings.get().automatic();
        started.getMatch().getWorld().getProspector(Side.PLAYER).setAutomatic(automatic);
    }

    /**
     * Start another match on the same board.
     */
    private void restart()
    {
        arena.restart();
        prepare(arena);
        if (screen != null)
        {
            refresh();
            listen();
        }
    }

    /**
     * Hear the match of the player, or the title alone.
     */
    private void listen()
    {
        if (arena.isPlayed())
        {
            sounds.follow(getWorld(), getMarks());
        }
        else
        {
            sounds.leave();
        }
    }

    /**
     * Load again what the board shows, for another match, another theme or another language.
     */
    private void refresh()
    {
        screen.close();
        screen = null;
        show();
    }

    /**
     * Load what the board shows, and dress the menus with it.
     */
    private void show()
    {
        final Settings chosen = settings.get();
        final StringTable strings = Strings.load(resources, getLanguage());
        shaders.setFiltered(chosen.filters());
        sounds.apply(chosen);
        screen = new BoardScreen(resources, store, arena.getBoard(), getWorld(), getTheme(), strings);
        menu.dress(screen.getPanel(), strings);
        menu.setSettings(chosen, getLanguage());
        resize(platform.getLogicalWidth(), platform.getLogicalHeight());
    }

    /**
     * Give the view and the interface the size of the frame when it changed.
     */
    private void fitFrame()
    {
        final int width = platform.getLogicalWidth();
        final int height = platform.getLogicalHeight();
        if (width != arena.getView().getFrameWidth() || height != arena.getView().getFrameHeight())
        {
            resize(width, height);
        }
    }

    /**
     * Give the view, the interface and the menus the size of the frame.
     * 
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     */
    private void resize(int width, int height)
    {
        arena.getView().resize(width, height);
        screen.getHud().resize(width, height);
        menu.resize(width, height);
    }

    /**
     * Take what the player chose, keep it for the next launch, and show it at once.
     * 
     * @param chosen What it chose.
     */
    private void apply(Settings chosen)
    {
        final Settings before = settings.get();
        settings.save(chosen);
        if (!before.board().equals(chosen.board()) && !arena.isPlayed())
        {
            arena = createArena(false);
            refresh();
        }
        else if (!before.theme().equals(chosen.theme()) || !before.language().equals(chosen.language()))
        {
            refresh();
        }
        else
        {
            shaders.setFiltered(chosen.filters());
            sounds.apply(chosen);
        }
    }

    /**
     * Does what the menus ask.
     */
    private final class Host implements MenuHost
    {
        /**
         * Create the host.
         */
        private Host()
        {
            super();
        }

        @Override
        public void play()
        {
            FirstScene.this.play();
        }

        @Override
        public void restart()
        {
            FirstScene.this.restart();
        }

        @Override
        public void leave()
        {
            arena = createArena(false);
            refresh();
            listen();
            menu.openTitle();
        }

        @Override
        public void quit()
        {
            context.getWiring().getLoop().stop();
        }

        @Override
        public void apply(Settings settings)
        {
            FirstScene.this.apply(settings);
        }

        @Override
        public void play(Cue cue)
        {
            sounds.getSpeaker().play(cue);
        }
    }
}
