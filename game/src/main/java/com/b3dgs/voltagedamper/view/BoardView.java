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

import com.b3dgs.lionengine.render.Viewport;

/**
 * The view of a board: the cell at the center of the frame and the zoom. The zoom is counted in pixels per cell of
 * a frame {@value #REFERENCE_HEIGHT} pixels high, so that a larger display shows the same part of the board with more
 * pixels. The board has X to the right and Y up, the frame Y down.
 */
public final class BoardView
{
    /** Pixels per cell of the pictures of the board: a view at this size shows them pixel for pixel. */
    public static final int ART = 64;
    /** Height of the frame the zoom is counted for, in pixels: the logical height of the interface. */
    public static final int REFERENCE_HEIGHT = 720;
    /** Zoom of the default view, in pixels per cell of the reference frame. */
    public static final double DEFAULT_ZOOM = 32.0;
    /** Closest zoom, in pixels per cell of the reference frame. */
    public static final double MAX_ZOOM = 64.0;
    /** How far the view may show past an edge of the board, in cells. */
    private static final double MARGIN = 2.0;
    /** Share of the way to the wanted zoom done per second, before the limit of one step. */
    private static final double EASE = 14.0;
    /** Difference of zoom under which the wanted zoom is reached. */
    private static final double REACHED = 0.01;

    /** The width of the board, in cells. */
    private final int boardWidth;
    /** The height of the board, in cells. */
    private final int boardHeight;
    /** The width of the frame, in pixels. */
    private int frameWidth = REFERENCE_HEIGHT;
    /** The height of the frame, in pixels. */
    private int frameHeight = REFERENCE_HEIGHT;
    /** The cell at the center of the frame, horizontally. */
    private double centerX;
    /** The cell at the center of the frame, vertically. */
    private double centerY;
    /** The cell the default view looks at, horizontally. */
    private double homeX;
    /** The cell the default view looks at, vertically. */
    private double homeY;
    /** The zoom, in pixels per cell of the reference frame. */
    private double zoom = DEFAULT_ZOOM;
    /** The zoom the view goes to. */
    private double wanted = DEFAULT_ZOOM;
    /** The farthest zoom, which shows the whole board. */
    private double minimum = DEFAULT_ZOOM;
    /** The point of the frame that keeps its cell while the zoom goes to the wanted one, horizontally. */
    private double anchorX;
    /** The point of the frame that keeps its cell while the zoom goes to the wanted one, vertically. */
    private double anchorY;
    /** The viewport of the current frame and zoom, created again only when one of them changes. */
    private Viewport viewport;

    /**
     * Create the view at the center of a board, at the default zoom.
     * 
     * @param boardWidth The width of the board, in cells.
     * @param boardHeight The height of the board, in cells.
     */
    public BoardView(int boardWidth, int boardHeight)
    {
        super();
        this.boardWidth = boardWidth;
        this.boardHeight = boardHeight;
        homeX = boardWidth / 2.0;
        homeY = boardHeight / 2.0;
        resize(frameWidth, frameHeight);
        home();
    }

    /**
     * Give the view the size of the frame. It keeps its center and shows the same height of board.
     * 
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     */
    public void resize(int width, int height)
    {
        frameWidth = Math.max(1, width);
        frameHeight = Math.max(1, height);
        final double cell = Math.min(frameWidth / (boardWidth + 2.0 * MARGIN),
                                     frameHeight / (boardHeight + 2.0 * MARGIN));
        final double fit = cell * REFERENCE_HEIGHT / frameHeight;
        minimum = Math.min(fit, DEFAULT_ZOOM);
        zoom = limit(zoom);
        wanted = limit(wanted);
        anchorX = frameWidth / 2.0;
        anchorY = frameHeight / 2.0;
        keepInBoard();
    }

    /**
     * Set what the default view looks at, the middle of the board at first. The view stays where it is.
     * 
     * @param cellX The cell, horizontally.
     * @param cellY The cell, vertically.
     */
    public void setHome(double cellX, double cellY)
    {
        homeX = cellX;
        homeY = cellY;
    }

    /**
     * Go back to the center of the board at the default zoom, at once.
     */
    public void home()
    {
        zoom = DEFAULT_ZOOM;
        wanted = DEFAULT_ZOOM;
        centerX = homeX;
        centerY = homeY;
        keepInBoard();
    }

    /**
     * Move the view over the board.
     * 
     * @param cellsX The move to the right, in cells.
     * @param cellsY The move up, in cells.
     */
    public void pan(double cellsX, double cellsY)
    {
        centerX += cellsX;
        centerY += cellsY;
        keepInBoard();
    }

    /**
     * Move the view by a distance on the frame, as a hand that drags the board does with the opposite of its move.
     * 
     * @param pixelsX The move to the right, in pixels of the frame.
     * @param pixelsY The move down, in pixels of the frame.
     */
    public void panPixels(double pixelsX, double pixelsY)
    {
        pan(pixelsX / getPixelsPerCell(), -pixelsY / getPixelsPerCell());
    }

    /**
     * Put a cell at the center of the frame.
     * 
     * @param cellX The cell, horizontally.
     * @param cellY The cell, vertically.
     */
    public void center(double cellX, double cellY)
    {
        centerX = cellX;
        centerY = cellY;
        keepInBoard();
    }

    /**
     * Ask for a zoom, reached smoothly by the next updates around a point of the frame that keeps its cell.
     * 
     * @param factor What multiplies the wanted zoom: above 1 to come closer.
     * @param frameX The point of the frame, horizontally.
     * @param frameY The point of the frame, vertically.
     */
    public void zoomTo(double factor, double frameX, double frameY)
    {
        wanted = limit(wanted * factor);
        anchorX = frameX;
        anchorY = frameY;
    }

    /**
     * Zoom at once around a point of the frame that keeps its cell, as two fingers do.
     * 
     * @param factor What multiplies the zoom: above 1 to come closer.
     * @param frameX The point of the frame, horizontally.
     * @param frameY The point of the frame, vertically.
     */
    public void zoomNow(double factor, double frameX, double frameY)
    {
        wanted = limit(zoom * factor);
        anchorX = frameX;
        anchorY = frameY;
        setZoom(wanted);
    }

    /**
     * Advance the zoom toward the wanted one by one fixed step.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(double stepSeconds)
    {
        if (Double.compare(zoom, wanted) != 0)
        {
            final double next = zoom + (wanted - zoom) * Math.min(1.0, EASE * stepSeconds);
            setZoom(Math.abs(wanted - next) < REACHED ? wanted : next);
        }
    }

    /**
     * Get the cell at the center of the frame, horizontally.
     * 
     * @return The cell.
     */
    public double getCenterX()
    {
        return centerX;
    }

    /**
     * Get the cell at the center of the frame, vertically.
     * 
     * @return The cell.
     */
    public double getCenterY()
    {
        return centerY;
    }

    /**
     * Get the zoom.
     * 
     * @return The zoom, in pixels per cell of the reference frame.
     */
    public double getZoom()
    {
        return zoom;
    }

    /**
     * Get the farthest zoom of the current frame.
     * 
     * @return The zoom, in pixels per cell of the reference frame.
     */
    public double getMinimumZoom()
    {
        return minimum;
    }

    /**
     * Get the size of a cell on the frame.
     * 
     * @return The pixels of the frame per cell.
     */
    public double getPixelsPerCell()
    {
        return zoom * frameHeight / REFERENCE_HEIGHT;
    }

    /**
     * Get the width of the frame.
     * 
     * @return The width in pixels.
     */
    public int getFrameWidth()
    {
        return frameWidth;
    }

    /**
     * Get the height of the frame.
     * 
     * @return The height in pixels.
     */
    public int getFrameHeight()
    {
        return frameHeight;
    }

    /**
     * Get the width of board the frame shows.
     * 
     * @return The width in cells.
     */
    public double getCellsWide()
    {
        return frameWidth / getPixelsPerCell();
    }

    /**
     * Get the height of board the frame shows.
     * 
     * @return The height in cells.
     */
    public double getCellsHigh()
    {
        return frameHeight / getPixelsPerCell();
    }

    /**
     * Get the cell under a point of the frame, horizontally.
     * 
     * @param frameX The point of the frame, horizontally.
     * @return The cell, with its fraction.
     */
    public double toCellX(double frameX)
    {
        return centerX + (frameX - frameWidth / 2.0) / getPixelsPerCell();
    }

    /**
     * Get the cell under a point of the frame, vertically.
     * 
     * @param frameY The point of the frame, vertically.
     * @return The cell, with its fraction.
     */
    public double toCellY(double frameY)
    {
        return centerY - (frameY - frameHeight / 2.0) / getPixelsPerCell();
    }

    /**
     * Get the viewport that draws the pictures of the board at the zoom of the view: the whole frame, one unit per
     * pixel of the pictures.
     * 
     * @return The viewport, the same instance while the frame and the zoom stay.
     */
    public Viewport getViewport()
    {
        final float scale = (float) (getPixelsPerCell() / ART);
        if (viewport == null
            || Float.compare(viewport.zoom(), scale) != 0
            || viewport.width() != frameWidth
            || viewport.height() != frameHeight)
        {
            viewport = new Viewport(0, 0, frameWidth, frameHeight, scale);
        }
        return viewport;
    }

    /**
     * Get the place of a cell under the viewport, horizontally.
     * 
     * @param cellX The cell, horizontally.
     * @return The place in pixels of the pictures from the left of the frame, on a whole pixel of the frame.
     */
    public float toViewX(double cellX)
    {
        final double scale = getPixelsPerCell() / ART;
        final double left = Math.rint((centerX * ART - frameWidth / (2.0 * scale)) * scale) / scale;
        return (float) (cellX * ART - left);
    }

    /**
     * Get the place of a cell under the viewport, vertically.
     * 
     * @param cellY The cell, vertically.
     * @return The place in pixels of the pictures from the top of the frame, on a whole pixel of the frame.
     */
    public float toViewY(double cellY)
    {
        final double scale = getPixelsPerCell() / ART;
        final double top = Math.rint(((boardHeight - centerY) * ART - frameHeight / (2.0 * scale)) * scale) / scale;
        return (float) ((boardHeight - cellY) * ART - top);
    }

    /**
     * Check whether a place is in the view, or close to it.
     * 
     * @param cellX The cell, horizontally.
     * @param cellY The cell, vertically.
     * @param margin How far out of the view counts, in cells.
     * @return <code>true</code> if it is.
     */
    public boolean isSeen(double cellX, double cellY, double margin)
    {
        return Math.abs(cellX - centerX) <= getCellsWide() / 2.0 + margin
               && Math.abs(cellY - centerY) <= getCellsHigh() / 2.0 + margin;
    }

    /**
     * Change the zoom, the anchor keeping its cell.
     * 
     * @param value The zoom, in pixels per cell of the reference frame.
     */
    private void setZoom(double value)
    {
        final double cellX = toCellX(anchorX);
        final double cellY = toCellY(anchorY);
        zoom = value;
        centerX = cellX - (anchorX - frameWidth / 2.0) / getPixelsPerCell();
        centerY = cellY + (anchorY - frameHeight / 2.0) / getPixelsPerCell();
        keepInBoard();
    }

    /**
     * Keep a zoom between the farthest and the closest.
     * 
     * @param value The zoom.
     * @return The zoom in its limits.
     */
    private double limit(double value)
    {
        return between(value, minimum, MAX_ZOOM);
    }

    /**
     * Keep the view on the board: no more than the margin past an edge, centered when it shows more than the board.
     */
    private void keepInBoard()
    {
        centerX = keep(centerX, getCellsWide() / 2.0, boardWidth);
        centerY = keep(centerY, getCellsHigh() / 2.0, boardHeight);
    }

    /**
     * Keep a value between two others. Written here: {@code Math.clamp} is missing on a part of the platforms.
     * 
     * @param value The value.
     * @param low The lowest.
     * @param high The highest.
     * @return The value in its limits.
     */
    private static double between(double value, double low, double high)
    {
        double kept = value;
        if (kept < low)
        {
            kept = low;
        }
        else if (kept > high)
        {
            kept = high;
        }
        return kept;
    }

    /**
     * Keep the center of the view on the board along one axis.
     * 
     * @param center The center, in cells.
     * @param half Half of what the frame shows, in cells.
     * @param size The size of the board, in cells.
     * @return The center in its limits.
     */
    private static double keep(double center, double half, int size)
    {
        if (2.0 * half >= size + 2.0 * MARGIN)
        {
            return size / 2.0;
        }
        return between(center, half - MARGIN, size - half + MARGIN);
    }
}
