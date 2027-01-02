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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.composition.GameLaunch;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordedStage;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.Game;
import com.b3dgs.voltagedamper.menu.Menu;
import com.b3dgs.voltagedamper.save.Settings;
import com.b3dgs.voltagedamper.save.SettingsFile;
import com.b3dgs.voltagedamper.strings.Strings;
import com.b3dgs.voltagedamper.view.BoardPainter;
import com.b3dgs.voltagedamper.view.BoardView;
import com.b3dgs.voltagedamper.view.Hud;
import com.b3dgs.voltagedamper.view.MenuPanel;
import com.b3dgs.voltagedamper.view.Theme;
import com.b3dgs.voltagedamper.view.Themes;
import com.b3dgs.voltagedamper.world.World;

/**
 * Test {@link FirstScene}.
 */
final class FirstSceneTest
{
    /** Width of the display. */
    private static final int WIDTH = 1280;
    /** Height of the display. */
    private static final int HEIGHT = 800;
    /** Duration of a step, in seconds. */
    private static final double STEP = 0.5;

    /** The platform, created with a frame smaller than its display. */
    private final HeadlessPlatform platform = new HeadlessPlatform(WIDTH / 2, HEIGHT / 2);
    /** The renderer. */
    private final RecordingBackend renderer = new RecordingBackend();
    /** The launch of the scene. */
    private final GameLaunch launch = new GameLaunch(Game.createOptions(), platform, renderer, () -> 0L);
    /** The scene. */
    private final FirstScene scene;

    /**
     * Create the test.
     */
    FirstSceneTest()
    {
        super();
        // The places of these tests are those of the small board
        new SettingsFile(launch.getContext().getSaves(), new Log()).save(Settings.DEFAULTS.withBoard("radio"));
        scene = new FirstScene(launch.getContext(), true);
    }

    /**
     * Press a key for one step.
     * 
     * @param key The key.
     */
    private void press(int key)
    {
        final InputState input = scene.getControls().getInput();
        input.press(key);
        input.advance();
        scene.update(1.0 / Game.RATE);
        input.release(key);
        input.advance();
        scene.update(1.0 / Game.RATE);
    }

    /**
     * Test that each update advances the steps and the simulated time.
     */
    @Test
    void testUpdate()
    {
        assertEquals(0L, scene.getSteps());

        scene.update(STEP);
        scene.update(STEP);

        assertEquals(2L, scene.getSteps());
        assertEquals(2 * STEP, scene.getTime());
    }

    /**
     * Test that the frame has the size of the display, and that the scene draws in it the board under its view, lit,
     * then its interface.
     */
    @Test
    void testFrame()
    {
        launch.start(context -> scene);
        platform.resize(WIDTH, HEIGHT);
        platform.iterate();
        scene.play();
        platform.iterate();
        platform.iterate();

        assertEquals(WIDTH, platform.getLogicalWidth());
        assertEquals(HEIGHT, platform.getLogicalHeight());
        assertEquals(WIDTH, scene.getView().getFrameWidth());
        assertEquals(HEIGHT, scene.getView().getFrameHeight());
        assertEquals(BoardView.DEFAULT_ZOOM * HEIGHT / BoardView.REFERENCE_HEIGHT, scene.getView().getPixelsPerCell());

        final List<RecordedCommand> frame = renderer.getLastFrame();
        assertTrue(frame.stream().anyMatch(command -> command.getLayer() == BoardPainter.LAYER_PARTS));
        assertTrue(frame.stream().anyMatch(command -> command.getLayer() == Hud.LAYER));
        final List<RecordedStage> stages = renderer.getStages(renderer.getFrameCount() - 1);
        assertEquals(2, stages.size());
        assertEquals(BoardPainter.LAYER_UNITS, stages.get(0).layer());
        assertFalse(stages.get(0).lights().isEmpty());
        launch.close();
    }

    /**
     * Test that the very first frame, before any step, shows the title and its menu over the lit side of the board, and
     * that the step after it does not make the view jump.
     */
    @Test
    void testFirstFrame()
    {
        scene.enter();
        final CommandBuffer commands = launch.getContext().getWiring().getCommands();
        scene.render(0.0, 0.0);
        final int drawn = commands.size();
        final double x = scene.getView().getCenterX();
        final double y = scene.getView().getCenterY();
        commands.clear();
        scene.update(1.0 / Game.RATE);
        scene.render(0.0, 0.0);

        assertEquals(x, scene.getView().getCenterX(), 0.1);
        assertEquals(y, scene.getView().getCenterY(), 0.1);
        assertEquals(drawn, commands.size(), 10.0);

        scene.exit();
        launch.close();
    }

    /**
     * Test that the match goes on with the steps of the scene: an ordered unit moves.
     */
    @Test
    void testOrder()
    {
        launch.start(context -> scene);
        platform.iterate();
        scene.play();
        final double x = scene.getWorld().getUnit(0).getX();

        assertTrue(scene.getWorld().getColony(Side.PLAYER).order(0, x + 3.0, scene.getWorld().getUnit(0).getY()));

        scene.update(STEP);

        assertTrue(scene.getWorld().getUnit(0).getX() > x);
        launch.close();
    }

    /**
     * Test that the current runs with the steps, and that a scene left draws nothing more and can be entered again.
     */
    @Test
    void testLeftAndEnteredAgain()
    {
        final double before = scene.getPulses().getDistance(0);
        scene.update(STEP);

        assertNotEquals(before, scene.getPulses().getDistance(0));

        final CommandBuffer commands = launch.getContext().getWiring().getCommands();
        scene.render(0.0, 0.0);

        assertEquals(0, commands.size());

        scene.enter();
        scene.update(STEP);
        scene.render(0.0, 0.0);

        assertTrue(commands.size() > 0);

        commands.clear();
        scene.exit();
        scene.exit();
        scene.update(STEP);
        scene.render(0.0, 0.0);

        assertEquals(0, commands.size());

        scene.enter();
        scene.render(0.0, 0.0);

        assertTrue(commands.size() > 0);

        scene.exit();
        launch.close();
    }

    /**
     * Test that the scene starts in the first theme, and that the key of the themes shows the board in the next one,
     * and in the first one again after the last.
     */
    @Test
    void testTheme()
    {
        launch.start(context -> scene);
        platform.iterate();
        scene.play();
        final List<Theme> themes = Themes.load(Game.createResources());
        final InputState input = scene.getControls().getInput();

        assertEquals(themes.get(0), scene.getTheme());

        for (int i = 1; i <= themes.size(); i++)
        {
            input.press(Key.T);
            input.advance();
            scene.update(STEP);
            input.release(Key.T);
            input.advance();
            scene.update(STEP);

            assertEquals(themes.get(i % themes.size()), scene.getTheme());

            platform.iterate();

            assertTrue(renderer.getLastFrame().stream().anyMatch(command -> command.getLayer() == Hud.LAYER));
        }
        launch.close();
    }

    /**
     * Test that a press after the end of the match starts another one, as new as the first: its units at their places,
     * its copper, nothing selected, the view at its start, and no texture left behind.
     */
    @Test
    void testAnotherMatch()
    {
        launch.start(context -> scene);
        platform.iterate();
        scene.play();
        final World first = scene.getWorld();
        final double x = first.getUnit(0).getX();
        final int units = first.getUnitCount();
        final int copper = first.getColony(Side.PLAYER).getCopper();
        assertTrue(first.getColony(Side.PLAYER).order(0, x + 3.0, first.getUnit(0).getY()));
        scene.getMarks().select(0);
        scene.getView().center(10.0, 10.0);
        first.getColony(Side.PLAYER).getGrid().remove(first.getColony(Side.PLAYER).getGrid().find(7.0, 16.0, 0.0));
        for (int i = 0; i < 4; i++)
        {
            scene.update(STEP);
        }

        assertEquals(Side.OPPONENT, first.getWinner());
        assertEquals(first, scene.getWorld());

        final InputState input = scene.getControls().getInput();
        input.press(Key.SPACE);
        input.advance();
        scene.update(1.0 / Game.RATE);

        final World second = scene.getWorld();
        assertNotEquals(first, second);
        assertNull(second.getWinner());
        assertEquals(units, second.getUnitCount());
        assertEquals(x, second.getUnit(0).getX());
        assertEquals(copper, second.getColony(Side.PLAYER).getCopper());
        assertEquals(World.NONE, scene.getMarks().getSelected());
        // The default view looks at the Transformer of the player, as near as the edge of the board lets it
        assertEquals(16.0, scene.getView().getCenterX());

        platform.iterate();

        assertTrue(renderer.getLastFrame().stream().anyMatch(command -> command.getLayer() == Hud.LAYER));
        launch.close();
    }

    /**
     * Test the title: two computers play under it, with the interface of no player, and a match starts from its pages.
     */
    @Test
    void testTitle()
    {
        launch.start(context -> scene);
        platform.iterate();

        assertFalse(scene.isPlayed());
        assertEquals(Strings.TITLE, scene.getMenu().getHeading());
        assertTrue(renderer.getLastFrame().stream().noneMatch(command -> command.getLayer() == Hud.LAYER));
        assertTrue(renderer.getLastFrame().stream().anyMatch(command -> command.getLayer() == MenuPanel.LAYER));

        final double x = scene.getView().getCenterX();
        for (int i = 0; i < 60; i++)
        {
            scene.update(STEP);
        }

        assertNotEquals(x, scene.getView().getCenterX());

        press(Key.ESCAPE);

        assertEquals(Strings.TITLE, scene.getMenu().getHeading());

        press(Key.ENTER);

        assertEquals(Menu.MATCH, scene.getMenu().getHeading());

        press(Key.ESCAPE);

        assertEquals(Strings.TITLE, scene.getMenu().getHeading());

        press(Key.ENTER);
        press(Key.DOWN);
        press(Key.DOWN);
        press(Key.ENTER);

        assertFalse(scene.getMenu().isOpen());
        assertTrue(scene.isPlayed());
        assertEquals("", scene.getMenu().getHeading());

        platform.iterate();

        assertTrue(renderer.getLastFrame().stream().anyMatch(command -> command.getLayer() == Hud.LAYER));
        assertTrue(renderer.getLastFrame().stream().noneMatch(command -> command.getLayer() == MenuPanel.LAYER));
        launch.close();
    }

    /**
     * Test the pause: nothing moves in the match, and its rows go on with it, start it again and leave it.
     */
    @Test
    void testPause()
    {
        launch.start(context -> scene);
        platform.iterate();
        scene.play();
        final World world = scene.getWorld();
        final double x = world.getUnit(0).getX();
        assertTrue(world.getColony(Side.PLAYER).order(0, x + 3.0, world.getUnit(0).getY()));
        press(Key.P);
        final double time = scene.getTime();
        final double stopped = world.getUnit(0).getX();

        assertEquals(Menu.PAUSE, scene.getMenu().getHeading());

        scene.update(STEP);

        assertEquals(stopped, world.getUnit(0).getX());
        assertEquals(time, scene.getTime());

        press(Key.P);

        assertFalse(scene.getMenu().isOpen());
        assertTrue(world.getUnit(0).getX() > stopped);

        press(Key.ESCAPE);

        assertEquals(Menu.PAUSE, scene.getMenu().getHeading());

        press(Key.DOWN);
        press(Key.DOWN);
        press(Key.SPACE);

        assertFalse(scene.getMenu().isOpen());
        assertTrue(scene.isPlayed());
        assertNotEquals(world, scene.getWorld());

        press(Key.BACK);
        press(Key.UP);
        press(Key.ENTER);

        assertFalse(scene.isPlayed());
        assertEquals(Strings.TITLE, scene.getMenu().getHeading());
        launch.close();
    }

    /**
     * Test that the options are applied at once and kept for the next launch: the volumes, the language, the theme and
     * the effects over the screen, then the board of the next match.
     */
    @Test
    void testSettingsKept()
    {
        launch.start(context -> scene);
        platform.iterate();
        press(Key.DOWN);
        press(Key.ENTER);

        assertEquals(Menu.OPTIONS, scene.getMenu().getHeading());

        press(Key.LEFT);
        press(Key.DOWN);
        press(Key.RIGHT);
        press(Key.DOWN);
        press(Key.DOWN);
        press(Key.RIGHT);
        press(Key.DOWN);
        press(Key.ENTER);
        platform.iterate();
        final Settings chosen = scene.getSettings();

        assertEquals(Settings.DEFAULTS.music() - 1, chosen.music());
        assertEquals(Settings.DEFAULTS.effects() + 1, chosen.effects());
        assertEquals("blue", chosen.theme());
        assertFalse(chosen.filters());
        assertEquals(1, renderer.getStages(renderer.getFrameCount() - 1).size());

        press(Key.UP);
        press(Key.UP);
        press(Key.LEFT);

        final int current = Strings.LANGUAGES.indexOf(Locale.getDefault().getLanguage());
        final int count = Strings.LANGUAGES.size();
        assertEquals(Strings.LANGUAGES.get((Math.max(0, current) + count - 1) % count), scene.getSettings().language());

        press(Key.ESCAPE);
        press(Key.UP);
        press(Key.ENTER);
        press(Key.LEFT);

        assertEquals("console", scene.getSettings().board());

        final FirstScene next = new FirstScene(launch.getContext(), false);

        assertEquals(scene.getSettings(), next.getSettings());
        assertEquals("blue", next.getTheme().name());
        launch.close();
    }

    /**
     * Test that the mode of the Smelters is the automatic one at a first launch, that it changes with its key, and that
     * the next match and the next launch keep it, while the computers of the title have the manual one.
     */
    @Test
    void testSmeltersKept()
    {
        launch.start(context -> scene);
        platform.iterate();

        assertTrue(scene.getSettings().automatic());
        assertFalse(scene.getWorld().getProspector(Side.PLAYER).isAutomatic());

        scene.play();

        assertTrue(scene.getWorld().getProspector(Side.PLAYER).isAutomatic());
        assertFalse(scene.getWorld().getProspector(Side.OPPONENT).isAutomatic());

        press(Key.G);

        assertFalse(scene.getWorld().getProspector(Side.PLAYER).isAutomatic());
        assertFalse(scene.getSettings().automatic());

        scene.play();

        assertFalse(scene.getWorld().getProspector(Side.PLAYER).isAutomatic());
        assertFalse(new FirstScene(launch.getContext(), false).getSettings().automatic());
        launch.close();
    }

    /**
     * Test the pointer on the menus: a press of a row, and the volume under a finger that slides.
     */
    @Test
    void testPointer()
    {
        launch.start(context -> scene);
        platform.resize(WIDTH, 720);
        platform.iterate();
        platform.iterate();
        final InputState input = scene.getControls().getInput();
        // The title has three rows of 50 pixels, the second one opens the options
        click(input, 640.0, 426.0);

        assertEquals(Menu.OPTIONS, scene.getMenu().getHeading());

        // The options have six rows, the first one is the music
        input.setPointer(0, 880.0, 255.0, true);
        input.press(PointerButton.LEFT);
        input.advance();
        scene.update(1.0 / Game.RATE);

        assertEquals(10, scene.getSettings().music());

        input.setPointer(0, 610.0, 255.0, true);
        input.advance();
        scene.update(1.0 / Game.RATE);

        assertEquals(0, scene.getSettings().music());

        input.release(PointerButton.LEFT);
        input.advance();
        scene.update(1.0 / Game.RATE);

        assertEquals(Menu.OPTIONS, scene.getMenu().getHeading());
        launch.close();
    }

    /**
     * Test that the last row of the title ends the game where it can be ended.
     */
    @Test
    void testQuit()
    {
        launch.start(context -> scene);
        platform.iterate();

        assertTrue(launch.getContext().getWiring().getLoop().isRunning());

        press(Key.UP);
        press(Key.ENTER);
        platform.iterate();

        assertFalse(launch.getContext().getWiring().getLoop().isRunning());
        launch.close();
    }

    /**
     * Click with the mouse.
     * 
     * @param input The state of the actions.
     * @param x The place, horizontally, in pixels.
     * @param y The place, vertically, in pixels.
     */
    private void click(InputState input, double x, double y)
    {
        input.setPointer(0, x, y, true);
        input.press(PointerButton.LEFT);
        input.advance();
        scene.update(1.0 / Game.RATE);
        input.release(PointerButton.LEFT);
        input.advance();
        scene.update(1.0 / Game.RATE);
    }
}
