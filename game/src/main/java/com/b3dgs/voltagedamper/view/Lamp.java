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

import com.b3dgs.lionengine.Angles;

/**
 * The lamp over the board: it drifts over the view, low, so that the relief shows and the shadows turn.
 */
final class Lamp
{
    /** Radius of the light, as a share of the largest side of the view. */
    private static final double RADIUS = 0.8;
    /** Height of the lamp, as a share of its radius. */
    private static final double HEIGHT = 0.22;
    /** How far the lamp drifts from the center of the view, as a share of its sides. */
    private static final double DRIFT = 0.22;
    /** Turn of the lamp around the center of the view, in degrees per second. */
    private static final double TURN = 14.0;
    /** Half, for the center. */
    private static final double HALF = 0.5;

    /** The place, horizontally, in pixels of the pictures from the left of the view. */
    private double x;
    /** The place, vertically, in pixels of the pictures from the top of the view. */
    private double y;
    /** The radius of the light, in pixels of the pictures. */
    private double radius = 1.0;

    /**
     * Create the lamp.
     */
    Lamp()
    {
        super();
    }

    /**
     * Put the lamp at its place.
     * 
     * @param view The view.
     * @param time The simulated time, in seconds.
     */
    void move(BoardView view, double time)
    {
        final double wide = view.getCellsWide() * BoardView.ART;
        final double high = view.getCellsHigh() * BoardView.ART;
        x = wide * (HALF + DRIFT * Angles.cos(time * TURN));
        y = high * (HALF + DRIFT * Angles.sin(time * TURN));
        radius = Math.max(wide, high) * RADIUS;
    }

    /**
     * Get the place, horizontally.
     * 
     * @return The place, in pixels of the pictures from the left of the view.
     */
    double getX()
    {
        return x;
    }

    /**
     * Get the place, vertically.
     * 
     * @return The place, in pixels of the pictures from the top of the view.
     */
    double getY()
    {
        return y;
    }

    /**
     * Get the radius of the light.
     * 
     * @return The radius, in pixels of the pictures.
     */
    double getRadius()
    {
        return radius;
    }

    /**
     * Get the height of the lamp over the board.
     * 
     * @return The height, in pixels of the pictures.
     */
    double getHeight()
    {
        return radius * HEIGHT;
    }
}
