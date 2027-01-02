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
 * tripped, the ring of what can be ordered, the tips of the buttons, and the end of the match.
 */
final class OrderPainter
{
    /** The counters. */
    private final Counters counters;
    /** The painter of the hints. */
    private final HintPainter hints;
    /** The painter of the ring. */
    private final RingPainter ring;
    /** The painter of the button that resets. */
    private final ResetPainter reset;
    /** The painter of the tips of the buttons. */
    private final ButtonPainter buttons;
    /** The painter of the end of the match. */
    private final OutcomePainter outcome;

    /**
     * Create the painter.
     * 
     * @param world The match.
     * @param textures The textures, with the shapes and the font.
     * @param strings The texts.
     * @param hud The interface, with its buttons.
     * @param theme The theme of the colors.
     */
    OrderPainter(World world, BoardTextures textures, StringTable strings, Hud hud, Theme theme)
    {
        super();
        final int lit = Theme.opaque(theme.display());
        counters = new Counters(world, textures, strings, lit);
        hints = new HintPainter(world, textures, strings);
        final TipPainter tips = new TipPainter(textures, lit);
        ring = new RingPainter(world, textures, strings, theme, tips);
        buttons = new ButtonPainter(world, hud, textures, strings, tips, lit);
        reset = new ResetPainter(world, textures, strings, hud.getResetButton(), lit);
        outcome = new OutcomePainter(world, textures, strings);
    }

    /**
     * Add the counters, the button, the hints, the ring, the tip and the end of the match to the commands, which have
     * no viewport.
     * 
     * @param commands The commands of the frame.
     * @param view The view, for the size of the frame.
     * @param marks What the player points at.
     * @param time The simulated time, in seconds.
     */
    void render(CommandBuffer commands, BoardView view, Marks marks, double time)
    {
        counters.render(commands, view, marks);
        reset.render(commands, time);
        hints.render(commands, view, marks);
        ring.render(commands, view, marks);
        buttons.render(commands, view, marks);
        outcome.render(commands, view);
    }
}
