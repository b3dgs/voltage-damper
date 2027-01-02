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

import java.util.EnumMap;
import java.util.Map;

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.strings.Strings;
import com.b3dgs.voltagedamper.world.Unit;
import com.b3dgs.voltagedamper.world.World;

/**
 * Draws what tells the buttons of the interface: the mode of the Smelters, the tip of the one the player stays on, and
 * on each one the button of the gamepad that does the same, while the gamepad is used.
 */
final class ButtonPainter
{
    /** The buttons. */
    private static final HudButton[] BUTTONS = HudButton.values();
    /** Height of the letters of a button of the gamepad, in reference pixels. */
    private static final double LETTERS = 10.0;
    /** Distance from the top of a button up to the letters over it, in reference pixels. */
    private static final double UP = 16.0;
    /** Distance from the button that resets, under the counters, to the letters beside it, in reference pixels. */
    private static final double BESIDE = 6.0;

    /** Height of the letters of the mode of the Smelters, in reference pixels. */
    static final double MODE = 10.0;

    /** The match. */
    private final World world;
    /** The interface. */
    private final Hud hud;
    /** The shapes. */
    private final Shapes shapes;
    /** The painter of the tips. */
    private final TipPainter painter;
    /** The lines of each button. */
    private final Map<HudButton, TipText> texts = new EnumMap<>(HudButton.class);
    /** The font. */
    private final StrokeFont font;
    /** The color of the automatic mode. */
    private final int lit;
    /** The automatic mode of the Smelters. */
    private final String automatic;
    /** Their manual mode. */
    private final String manual;
    /** Why nothing can be reset yet. */
    private final String dark;
    /** Why no army is selected. */
    private final String unarmed;

    /**
     * Create the painter.
     * 
     * @param world The match.
     * @param hud The interface.
     * @param textures The textures, with the shapes and the font.
     * @param strings The texts.
     * @param painter The painter of the tips.
     * @param lit The color of the lit segments.
     */
    ButtonPainter(World world, Hud hud, BoardTextures textures, StringTable strings, TipPainter painter, int lit)
    {
        super();
        this.world = world;
        this.hud = hud;
        this.painter = painter;
        this.lit = lit;
        shapes = textures.getShapes();
        font = textures.getFont();
        automatic = strings.get(Strings.AUTOMATIC);
        manual = strings.get(Strings.MANUAL);
        for (final HudButton button : BUTTONS)
        {
            texts.put(button, TipText.of(strings, button));
        }
        dark = strings.get(Strings.DARK);
        unarmed = strings.get(Strings.UNARMED);
    }

    /**
     * Add the mode of the Smelters, the buttons of the gamepad and the tip to the commands, which have no viewport.
     * 
     * @param commands The commands of the frame.
     * @param view The view, for the size of the frame.
     * @param marks What the player points at.
     */
    void render(CommandBuffer commands, BoardView view, Marks marks)
    {
        final Tip tip = marks.getTip();
        shapes.layer(Hud.LAYER).blend(BlendMode.NORMAL);
        renderMode(commands);
        if (marks.isCursorShown())
        {
            renderPad(commands, tip);
        }
        final HudButton shown = tip.getShown();
        if (shown != null && hud.isShown(shown))
        {
            painter.render(commands,
                           view,
                           texts.get(shown),
                           tip.getKey(),
                           getRefusal(shown),
                           hud.getLeft(shown),
                           hud.getTop(shown),
                           hud.getBottom(shown));
        }
    }

    /**
     * Write the mode of the Smelters on its button: lit in the automatic one, printed in the manual one.
     * 
     * @param commands The commands of the frame.
     */
    private void renderMode(CommandBuffer commands)
    {
        final boolean alone = world.getProspector(Side.PLAYER).isAutomatic();
        final String mode = alone ? automatic : manual;
        final double size = MODE * hud.getUnit();
        final double top = hud.getTop(HudButton.SMELTERS);
        final double side = hud.getBottom(HudButton.SMELTERS) - top;
        final double room = hud.getWidth(HudButton.SMELTERS) - side;
        final double left = hud.getLeft(HudButton.SMELTERS) + side + (room - font.getWidth(mode, size)) / 2.0;
        shapes.color(alone ? lit : Display.PRINTED);
        font.draw(commands, shapes, mode, left, top + (side - size) / 2.0, size);
    }

    /**
     * Add the button of the gamepad over each button of the interface, or beside the one that resets.
     * 
     * @param commands The commands of the frame.
     * @param tip The tip, with the names of the buttons of the gamepad.
     */
    private void renderPad(CommandBuffer commands, Tip tip)
    {
        final double unit = hud.getUnit();
        for (final HudButton button : BUTTONS)
        {
            final String key = tip.getPadKey(button);
            if (key != null && hud.isShown(button))
            {
                final double width = painter.getKeyWidth(key, LETTERS) * unit;
                final double left = hud.getLeft(button);
                final double top = hud.getTop(button);
                if (button == HudButton.RESET)
                {
                    final double middle = (top + hud.getBottom(button) - LETTERS * unit) / 2.0;
                    final double x = left + hud.getWidth(button) + BESIDE * unit;
                    painter.renderKey(commands, key, x, middle, LETTERS, unit);
                }
                else
                {
                    final double x = left + (hud.getWidth(button) - width) / 2.0;
                    painter.renderKey(commands, key, x, top - UP * unit, LETTERS, unit);
                }
            }
        }
    }

    /**
     * Get why a press of a button would do nothing now.
     * 
     * @param button The button.
     * @return The reason, <code>null</code> if it would do something.
     */
    private String getRefusal(HudButton button)
    {
        return switch (button)
        {
            case RESET -> world.getColony(Side.PLAYER).getBreaker().isReady() ? null : dark;
            case ARMY -> hasArmy() ? null : unarmed;
            case THEME, SMELTERS -> null;
        };
    }

    /**
     * Check if the player has a unit that fights and obeys.
     * 
     * @return <code>true</code> if it has.
     */
    private boolean hasArmy()
    {
        boolean found = false;
        for (int i = 0; i < world.getUnitCount() && !found; i++)
        {
            final Unit unit = world.getUnit(i);
            found = unit.getSide() == Side.PLAYER
                    && !unit.isLost()
                    && unit.getFight() != null
                    && unit.isControlled();
        }
        return found;
    }
}
