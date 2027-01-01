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

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.composition.GameLaunch;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordedStage;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.Game;
import com.b3dgs.voltagedamper.view.BoardPainter;
import com.b3dgs.voltagedamper.view.BoardView;
import com.b3dgs.voltagedamper.view.Hud;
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
    private final FirstScene scene = new FirstScene(launch.getContext());

    /**
     * Create the test.
     */
    FirstSceneTest()
    {
        super();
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
        assertEquals(1, stages.size());
        assertEquals(BoardPainter.LAYER_UNITS, stages.get(0).layer());
        assertFalse(stages.get(0).lights().isEmpty());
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
     * Test that the scene starts in the first theme, and that the key of the themes shows the board in the next one, and
     * in the first one again after the last.
     */
    @Test
    void testTheme()
    {
        launch.start(context -> scene);
        platform.iterate();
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
        assertEquals(24.0, scene.getView().getCenterX());

        platform.iterate();

        assertTrue(renderer.getLastFrame().stream().anyMatch(command -> command.getLayer() == Hud.LAYER));
        launch.close();
    }
}
