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

/**
 * The place of the button that resets what an overload tripped: under the counters, in the middle of the frame, of a
 * size for a finger.
 */
final class ResetButton
{
    /** Distance from the top of the frame, in reference pixels: what the counters take. */
    private static final double TOP = 70.0;
    /** Width, in reference pixels. */
    private static final double WIDTH = 250.0;
    /** Height, in reference pixels. */
    private static final double HEIGHT = 48.0;

    /** Pixels of the frame per reference pixel. */
    private double unit = 1.0;
    /** The left, in pixels. */
    private double x;

    /**
     * Create the button, which needs the size of the frame.
     */
    ResetButton()
    {
        super();
    }

    /**
     * Place the button in a frame.
     * 
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     */
    void resize(int width, int height)
    {
        unit = Math.max(1, height) / (double) BoardView.REFERENCE_HEIGHT;
        x = (width - getWidth()) / 2.0;
    }

    /**
     * Check if a point of the frame is on the button.
     * 
     * @param frameX The point, horizontally.
     * @param frameY The point, vertically.
     * @return <code>true</code> if it is.
     */
    boolean contains(double frameX, double frameY)
    {
        return frameX >= x && frameX < x + getWidth() && frameY >= getY() && frameY < getY() + getHeight();
    }

    /**
     * Get the left.
     * 
     * @return The place in pixels.
     */
    double getX()
    {
        return x;
    }

    /**
     * Get the top.
     * 
     * @return The place in pixels.
     */
    double getY()
    {
        return TOP * unit;
    }

    /**
     * Get the width.
     * 
     * @return The width in pixels.
     */
    double getWidth()
    {
        return WIDTH * unit;
    }

    /**
     * Get the height.
     * 
     * @return The height in pixels.
     */
    double getHeight()
    {
        return HEIGHT * unit;
    }

    /**
     * Get the size of the interface.
     * 
     * @return The pixels of the frame per reference pixel.
     */
    double getUnit()
    {
        return unit;
    }
}
