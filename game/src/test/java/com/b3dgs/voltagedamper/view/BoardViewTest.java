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
package com.b3dgs.voltagedamper.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.Viewport;

/**
 * Test {@link BoardView}.
 */
final class BoardViewTest
{
    /** Precision of a place. */
    private static final double PRECISION = 1.0E-6;
    /** Width of the board, in cells. */
    private static final int WIDTH = 48;
    /** Height of the board, in cells. */
    private static final int HEIGHT = 32;
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / 60.0;

    /** The view. */
    private final BoardView view = new BoardView(WIDTH, HEIGHT);

    /**
     * Create the test.
     */
    BoardViewTest()
    {
        super();
    }

    /**
     * Test that the default view shows the same height of board on every display, with more pixels on a larger one,
     * and the pictures pixel for pixel on a display twice the reference.
     */
    @Test
    void testDefaultView()
    {
        view.resize(1280, 720);

        assertEquals(24.0, view.getCenterX(), PRECISION);
        assertEquals(16.0, view.getCenterY(), PRECISION);
        assertEquals(32.0, view.getPixelsPerCell(), PRECISION);
        assertEquals(40.0, view.getCellsWide(), PRECISION);
        assertEquals(22.5, view.getCellsHigh(), PRECISION);
        assertEquals(new Viewport(0, 0, 1280, 720, 0.5F), view.getViewport());

        view.resize(2560, 1440);

        assertEquals(64.0, view.getPixelsPerCell(), PRECISION);
        assertEquals(22.5, view.getCellsHigh(), PRECISION);
        assertEquals(new Viewport(0, 0, 2560, 1440, 1.0F), view.getViewport());
        assertEquals(2560, view.getFrameWidth());
        assertEquals(1440, view.getFrameHeight());
    }

    /**
     * Test that the viewport is created again only when the frame or the zoom changes.
     */
    @Test
    void testViewportKept()
    {
        view.resize(1280, 720);
        final Viewport viewport = view.getViewport();
        view.pan(1.0, 1.0);

        assertSame(viewport, view.getViewport());

        view.zoomNow(1.5, 0.0, 0.0);

        assertNotSame(viewport, view.getViewport());
    }

    /**
     * Test the cell under a point of the frame, and the place of a cell under the viewport: Y up on the board, down
     * on the frame.
     */
    @Test
    void testPlaces()
    {
        view.resize(1280, 720);

        assertEquals(24.0, view.toCellX(640.0), PRECISION);
        assertEquals(16.0, view.toCellY(360.0), PRECISION);
        assertEquals(4.0, view.toCellX(0.0), PRECISION);
        assertEquals(27.25, view.toCellY(0.0), PRECISION);
        assertEquals(0.0F, view.toViewX(4.0), (float) PRECISION);
        assertEquals(0.0F, view.toViewY(27.25), (float) PRECISION);
        assertEquals(1280.0F, view.toViewX(24.0), (float) PRECISION);
        assertEquals(720.0F + 64.0F, view.toViewY(15.0), (float) PRECISION);
    }

    /**
     * Test that a zoom keeps the cell under its point of the frame, at once or after the updates of a smooth one.
     */
    @Test
    void testZoomKeepsThePoint()
    {
        view.resize(1280, 720);
        final double cellX = view.toCellX(900.0);
        final double cellY = view.toCellY(200.0);

        view.zoomNow(1.5, 900.0, 200.0);

        assertEquals(48.0, view.getZoom(), PRECISION);
        assertEquals(cellX, view.toCellX(900.0), PRECISION);
        assertEquals(cellY, view.toCellY(200.0), PRECISION);

        view.zoomTo(1.25, 900.0, 200.0);

        assertEquals(48.0, view.getZoom(), PRECISION);

        view.update(STEP);

        assertTrue(view.getZoom() > 48.0 && view.getZoom() < 60.0);

        for (int i = 0; i < 120; i++)
        {
            view.update(STEP);
        }

        assertEquals(60.0, view.getZoom(), PRECISION);
        assertEquals(cellX, view.toCellX(900.0), PRECISION);
        assertEquals(cellY, view.toCellY(200.0), PRECISION);
    }

    /**
     * Test the limits of the zoom: the closest one, and the farthest, which shows the whole board at its center.
     */
    @Test
    void testZoomLimits()
    {
        view.resize(1280, 720);
        view.zoomNow(100.0, 0.0, 0.0);

        assertEquals(BoardView.MAX_ZOOM, view.getZoom(), PRECISION);

        view.zoomNow(0.001, 0.0, 0.0);

        assertEquals(view.getMinimumZoom(), view.getZoom(), PRECISION);
        assertEquals(20.0, view.getMinimumZoom(), PRECISION);
        assertTrue(view.getCellsWide() >= WIDTH);
        assertTrue(view.getCellsHigh() >= HEIGHT);
        assertEquals(24.0, view.getCenterX(), PRECISION);
        assertEquals(16.0, view.getCenterY(), PRECISION);

        view.pan(5.0, 5.0);

        assertEquals(24.0, view.getCenterX(), PRECISION);
        assertEquals(16.0, view.getCenterY(), PRECISION);
    }

    /**
     * Test that the view stops two cells past the edges of the board, and comes back home.
     */
    @Test
    void testKeptOnBoard()
    {
        view.resize(1280, 720);
        view.pan(-100.0, 100.0);

        assertEquals(18.0, view.getCenterX(), PRECISION);
        assertEquals(22.75, view.getCenterY(), PRECISION);

        view.center(100.0, -100.0);

        assertEquals(30.0, view.getCenterX(), PRECISION);
        assertEquals(9.25, view.getCenterY(), PRECISION);

        view.center(24.0, 16.0);
        view.panPixels(64.0, 32.0);

        assertEquals(26.0, view.getCenterX(), PRECISION);
        assertEquals(15.0, view.getCenterY(), PRECISION);

        view.zoomNow(2.0, 0.0, 0.0);
        view.home();

        assertEquals(BoardView.DEFAULT_ZOOM, view.getZoom(), PRECISION);
        assertEquals(24.0, view.getCenterX(), PRECISION);
        assertEquals(16.0, view.getCenterY(), PRECISION);
    }

    /**
     * Test that a frame without size is taken as one pixel.
     */
    @Test
    void testEmptyFrame()
    {
        view.resize(0, 0);

        assertEquals(1, view.getFrameWidth());
        assertEquals(1, view.getFrameHeight());
    }
}
