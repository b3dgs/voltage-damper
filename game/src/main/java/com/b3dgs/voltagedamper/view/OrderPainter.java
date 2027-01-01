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

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.voltagedamper.world.World;

/**
 * Draws what the player spends and orders over the board: the counters, the button that resets what
 * tripped, the ring of what can be ordered, and the end of the match.
 */
final class OrderPainter
{
    /** The counters. */
    private final Counters counters;
    /** The painter of the ring. */
    private final RingPainter ring;
    /** The painter of the button that resets. */
    private final ResetPainter reset;
    /** The painter of the end of the match. */
    private final OutcomePainter outcome;
    /** The color of the borders. */
    private final int accent;

    /**
     * Create the painter.
     * 
     * @param world The match.
     * @param textures The textures, with the shapes and the font.
     * @param strings The texts.
     * @param button The button that resets.
     * @param accent The color of the borders.
     */
    OrderPainter(World world, BoardTextures textures, StringTable strings, ResetButton button, int accent)
    {
        super();
        this.accent = accent;
        counters = new Counters(world, textures, strings);
        ring = new RingPainter(world, textures, strings);
        reset = new ResetPainter(world, textures, strings, button);
        outcome = new OutcomePainter(world, textures, strings);
    }

    /**
     * Add the counters, the button, the ring and the end of the match to the commands, which have no viewport.
     * 
     * @param commands The commands of the frame.
     * @param view The view, for the size of the frame.
     * @param marks What the player points at.
     * @param time The simulated time, in seconds.
     */
    void render(CommandBuffer commands, BoardView view, Marks marks, double time)
    {
        counters.render(commands, view, marks, accent);
        reset.render(commands, time);
        ring.render(commands, marks.getRing(), accent);
        outcome.render(commands, view);
    }
}
