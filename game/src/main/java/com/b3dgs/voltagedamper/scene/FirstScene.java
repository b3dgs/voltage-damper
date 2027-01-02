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
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.BoardLoader;
import com.b3dgs.voltagedamper.board.Pulses;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.effect.Shaders;
import com.b3dgs.voltagedamper.input.Controls;
import com.b3dgs.voltagedamper.strings.Strings;
import com.b3dgs.voltagedamper.view.BoardScreen;
import com.b3dgs.voltagedamper.view.BoardView;
import com.b3dgs.voltagedamper.view.Marks;
import com.b3dgs.voltagedamper.view.Theme;
import com.b3dgs.voltagedamper.view.Themes;
import com.b3dgs.voltagedamper.world.World;

/**
 * The initial scene: the board {@value #BOARD_NAME} under its zooming view and its interface, with the fields of power
 * and the units that obey in them, and the pulses of current on its traces, in a theme of colors the player changes.
 * Its state changes only in {@link #update(double)}, at the fixed rate of the game, and
 * {@link #render(double, double)} reads it.
 */
public final class FirstScene implements Scene
{
    /** The name of the board. */
    public static final String BOARD_NAME = "radio";

    /** The platform, whose surface gives the size of the frame. */
    private final Platform platform;
    /** The commands of the frame. */
    private final CommandBuffer commands;
    /** The store of the renderer. */
    private final TextureStore store;
    /** The shaders of the game. */
    private final Shaders shaders;
    /** The game resources. */
    private final Resources resources;
    /** The board. */
    private final Board board;
    /** The pulses of current. */
    private final Pulses pulses;
    /** The view. */
    private final BoardView view;
    /** The match played on the board. */
    private Match match;
    /** The number of matches played before this one. */
    private int matches;
    /** The controls of the view. */
    private final Controls controls;
    /** The texts, in the language of the player. */
    private final StringTable strings;
    /** The themes of the colors. */
    private final List<Theme> themes;
    /** The rank of the current theme. */
    private int themeRank;
    /** What the board shows, from {@link #enter()} to {@link #exit()}. */
    private BoardScreen screen;
    /** Number of update steps since the start. */
    private long steps;
    /** Simulated time since the start, in seconds. */
    private double time;

    /**
     * Create the scene in its initial state, and give its controls to the launcher.
     * 
     * @param context What the launcher gives the game, its options holding the game resources.
     * @throws com.b3dgs.lionengine.DefinitionException If the board or the bindings are invalid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the board or the bindings cannot be read.
     */
    public FirstScene(GameContext context)
    {
        super();
        platform = context.getPlatform();
        commands = context.getWiring().getCommands();
        store = context.getRenderer().getTextureStore();
        shaders = Shaders.register(context.getRenderer());
        resources = context.getOptions().shaders();
        board = BoardLoader.load(resources, BOARD_NAME);
        pulses = new Pulses(board);
        view = new BoardView(board.width(), board.height());
        strings = Strings.load(resources, Locale.getDefault().getLanguage());
        themes = Themes.load(resources);
        controls = new Controls(resources);
        match = new Match(board, controls.getInput(), World.SEED, true);
        context.addInput(controls.getInput());
    }

    /**
     * Enter the scene: the frame takes the size of the surface, one pixel of the frame per pixel of the display, and
     * the pictures of the board are loaded.
     */
    @Override
    public void enter()
    {
        platform.setLogicalSize(new LogicalSize(platform.getSurfaceWidth(), platform.getSurfaceHeight()));
        screen = createScreen();
        fitFrame();
    }

    /**
     * Advance the state by one fixed step: the controls move the view and give the orders, then the match goes on.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    @Override
    public void update(double stepSeconds)
    {
        steps++;
        time += stepSeconds;
        pulses.update(stepSeconds);
        if (screen != null)
        {
            fitFrame();
            controls.update(view, screen.getHud(), stepSeconds);
            match.command(view, screen.getHud(), stepSeconds);
            if (match.getCommander().isAgain())
            {
                restart();
                refresh();
            }
            if (controls.takeThemeChange())
            {
                themeRank = (themeRank + 1) % themes.size();
                refresh();
            }
        }
        match.update(stepSeconds);
        shaders.update(getWorld().getColony(Side.PLAYER).getBreaker().isTripped(), stepSeconds);
    }

    /**
     * Draw the current state: the board under its view, then the interface.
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
            screen.render(commands, view, pulses, match.getCommander().getMarks(), shaders, time);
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
            screen.close();
            screen = null;
        }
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
     * Get the simulated time since the start.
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
        return view;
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
     * Get the current theme.
     * 
     * @return The theme.
     */
    public Theme getTheme()
    {
        return themes.get(themeRank);
    }

    /**
     * Get the match played on the board.
     * 
     * @return The match.
     */
    public World getWorld()
    {
        return match.getWorld();
    }

    /**
     * Get what the player points at.
     * 
     * @return The marks.
     */
    public Marks getMarks()
    {
        return match.getCommander().getMarks();
    }

    /**
     * Get the pulses of current.
     * 
     * @return The pulses.
     */
    public Pulses getPulses()
    {
        return pulses;
    }

    /**
     * Start a new match on the same board, with other chances. Nothing of the last one is kept but the theme
     * and the mode of the Smelters.
     */
    private void restart()
    {
        matches++;
        final boolean automatic = getWorld().getProspector(Side.PLAYER).isAutomatic();
        match = new Match(board, controls.getInput(), World.SEED + matches, automatic);
        view.home();
    }

    /**
     * Load again what the board shows, for another match or another theme.
     */
    private void refresh()
    {
        screen.close();
        screen = null;
        screen = createScreen();
        fitFrame();
    }

    /**
     * Load what the board shows in the current theme.
     * 
     * @return What the board shows.
     */
    private BoardScreen createScreen()
    {
        final BoardScreen created = new BoardScreen(resources,
                                                    store,
                                                    board,
                                                    match.getWorld(),
                                                    themes.get(themeRank),
                                                    themes.get((themeRank + 1) % themes.size()),
                                                    strings);
        created.getHud().resize(view.getFrameWidth(), view.getFrameHeight());
        return created;
    }

    /**
     * Give the view and the interface the size of the frame when it changed.
     */
    private void fitFrame()
    {
        final int width = platform.getLogicalWidth();
        final int height = platform.getLogicalHeight();
        if (width != view.getFrameWidth() || height != view.getFrameHeight())
        {
            view.resize(width, height);
            screen.getHud().resize(width, height);
        }
    }
}
