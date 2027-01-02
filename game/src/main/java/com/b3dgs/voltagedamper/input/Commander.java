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
package com.b3dgs.voltagedamper.input;

import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.TouchGesture;
import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.power.PowerGrid;
import com.b3dgs.voltagedamper.roster.Boost;
import com.b3dgs.voltagedamper.roster.Buildable;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.view.BoardView;
import com.b3dgs.voltagedamper.view.Hint;
import com.b3dgs.voltagedamper.view.Hud;
import com.b3dgs.voltagedamper.view.HudButton;
import com.b3dgs.voltagedamper.view.Marks;
import com.b3dgs.voltagedamper.view.Ring;
import com.b3dgs.voltagedamper.view.Selection;
import com.b3dgs.voltagedamper.view.Tip;
import com.b3dgs.voltagedamper.world.Colony;
import com.b3dgs.voltagedamper.world.Prospector;
import com.b3dgs.voltagedamper.world.Target;
import com.b3dgs.voltagedamper.world.Unit;
import com.b3dgs.voltagedamper.world.World;

/**
 * The orders of the player, from each device. With the left button, a finger or the cursor of the gamepad, a press
 * of a unit selects it, with those of its kind around it when it fights, a press of a footprint opens the ring of
 * what can be ordered there, whose choices are pressed the same way, and a press of a chip with copper sends a
 * Smelter to it. The right button, a finger elsewhere and the other button of the gamepad order the selected units:
 * to fight the enemy there, to work on the footprint when they have work there, to go to the place otherwise. One
 * action, or the button of the interface, selects all the units that fight, and another one changes the mode of the
 * Smelters. The cursor of the gamepad keeps the view around it, and goes by itself to the unit or the footprint next
 * to it once its stick is released; while the ring is open, the stick chooses in it. One action, or a press of the
 * button of the interface, resets what an overload tripped. A press held longer than a tap orders nothing: it shows
 * the tip of the button or of the choice. Once the match is over, a press plays again.
 */
public final class Commander
{
    /** Speed of the cursor at the default zoom, in cells per second. */
    public static final double CURSOR_SPEED = 16.0;
    /** How far from a unit the mouse selects it, in cells. */
    private static final double MOUSE_REACH = 0.9;
    /** How far from a unit a finger or the cursor selects it, in cells. */
    private static final double WIDE_REACH = 1.4;
    /** How far around a footprint the mouse presses it, in cells. */
    private static final double MOUSE_MARGIN = 0.1;
    /** How far around a footprint a finger or the cursor presses it, in cells. */
    private static final double WIDE_MARGIN = 0.5;
    /** Share of the way to what it goes to the cursor does per second, before the limit of one step. */
    private static final double SNAP = 12.0;
    /** How close to an edge of the frame the cursor goes before the view follows it, in cells. */
    private static final double EDGE = 3.0;
    /** How far from each other the units of a squad are, in cells. */
    private static final double SQUAD = 3.0;
    /** The time the end of a match shows before a press plays again, in seconds. */
    private static final double END_TIME = 1.5;
    /** How far the stick is pushed to choose in the ring. */
    private static final double AIMED = 0.5;

    /** The state of the actions. */
    private final InputState input;
    /** The match. */
    private final World world;
    /** What the player has. */
    private final Colony player;
    /** What the player points at. */
    private final Marks marks = new Marks();
    /** What can be ordered on a footprint. */
    private final Ring ring = marks.getRing();
    /** The tap of a finger, or the click of the mouse. */
    private final TouchGesture gesture = new TouchGesture();
    /** The button of the interface the player stays on. */
    private final Pointer pointer;
    /** <code>true</code> if the gesture started on the map. */
    private boolean onMap;
    /** The button of the interface the gesture started on, <code>null</code> if none. */
    private HudButton button;
    /** The time since the end of the match, in seconds. */
    private double ended;
    /** <code>true</code> once the player asked to play again. */
    private boolean again;
    /** <code>true</code> once the player cancelled with nothing to cancel, not taken yet. */
    private boolean leaving;
    /** The last place of the pointer, horizontally. */
    private double lastX;
    /** The last place of the pointer, vertically. */
    private double lastY;

    /**
     * Create the orders.
     * 
     * @param input The state of the actions.
     * @param world The match.
     */
    public Commander(InputState input, World world)
    {
        super();
        this.input = input;
        this.world = world;
        player = world.getColony(Side.PLAYER);
        pointer = new Pointer(input, marks.getTip());
    }

    /**
     * Get what the player points at.
     * 
     * @return The marks.
     */
    public Marks getMarks()
    {
        return marks;
    }

    /**
     * Give the orders of one fixed step.
     * 
     * @param view The view, which follows the cursor of the gamepad.
     * @param hud The interface, whose map takes an order too.
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(BoardView view, Hud hud, double stepSeconds)
    {
        marks.update(stepSeconds);
        marks.getSelection().update(world);
        if (world.getWinner() == null)
        {
            command(view, hud, stepSeconds);
        }
        else
        {
            end(stepSeconds);
        }
    }

    /**
     * Check if the player asked to play again, once the match is over.
     * 
     * @return <code>true</code> if it did.
     */
    public boolean isAgain()
    {
        return again;
    }

    /**
     * Take the cancel that had nothing to close nor to release since the last call: it asks for the pause.
     * 
     * @return <code>true</code> if there was one.
     */
    public boolean takeLeave()
    {
        final boolean taken = leaving;
        leaving = false;
        return taken;
    }

    /**
     * Wait for a press once the match is over.
     * 
     * @param stepSeconds The duration of the step, in seconds.
     */
    private void end(double stepSeconds)
    {
        ring.close();
        marks.select(World.NONE);
        marks.getTip().point(null, Tip.Device.KEYBOARD, stepSeconds);
        ended += stepSeconds;
        gesture.update(input, stepSeconds);
        final boolean pressed = gesture.wasTapped()
                                || input.wasPressed(Controls.CURSOR_SELECT)
                                || input.wasPressed(Controls.RESET);
        leaving |= input.wasPressed(Controls.CANCEL);
        again |= pressed && ended >= END_TIME;
    }

    /**
     * Give the orders of one fixed step while the match goes on.
     * 
     * @param view The view, which follows the cursor of the gamepad.
     * @param hud The interface, whose map takes an order too.
     * @param stepSeconds The duration of the step, in seconds.
     */
    private void command(BoardView view, Hud hud, double stepSeconds)
    {
        ring.update(world, view);
        point(view, hud, stepSeconds);
        react();
        final double stickX = input.getValue(Controls.CURSOR_X);
        final double stickY = input.getValue(Controls.CURSOR_Y);
        final boolean moved = Double.compare(stickX, 0.0) != 0 || Double.compare(stickY, 0.0) != 0;
        final boolean selects = input.wasPressed(Controls.CURSOR_SELECT);
        final boolean orders = input.wasPressed(Controls.CURSOR_ORDER);
        if (!marks.isCursorShown() && (moved || selects || orders))
        {
            marks.showCursor(view.getCenterX(), view.getCenterY());
        }
        else if (marks.isCursorShown())
        {
            final double speed = CURSOR_SPEED * BoardView.DEFAULT_ZOOM / view.getZoom() * stepSeconds;
            if (ring.isOpen())
            {
                moveCursor(view, 0.0, 0.0, false, 0.0);
                aim(stickX, stickY);
            }
            else
            {
                moveCursor(view, stickX * speed, stickY * speed, moved, Math.min(1.0, SNAP * stepSeconds));
            }
            act(selects, orders);
        }
        ring.update(world, view);
    }

    /**
     * Apply the actions that are the same wherever the player points.
     */
    private void react()
    {
        if (input.wasPressed(Controls.CANCEL))
        {
            cancel();
        }
        if (input.wasPressed(Controls.RESET))
        {
            player.reset();
        }
        if (input.wasPressed(Controls.ARMY))
        {
            selectArmy();
        }
        if (input.wasPressed(Controls.SMELTERS))
        {
            switchSmelters();
        }
    }

    /**
     * Change the mode of the Smelters, automatic or manual.
     */
    private void switchSmelters()
    {
        final Prospector prospector = world.getProspector(Side.PLAYER);
        prospector.setAutomatic(!prospector.isAutomatic());
    }

    /**
     * Select all the units of the player that fight and obey.
     */
    private void selectArmy()
    {
        ring.close();
        marks.select(World.NONE);
        for (int i = 0; i < world.getUnitCount(); i++)
        {
            final Unit unit = world.getUnit(i);
            if (isFighter(unit) && unit.isControlled())
            {
                marks.getSelection().add(i);
            }
        }
    }

    /**
     * Select a unit, with its squad if it fights: those of its kind, each one near another. A press of a squad that is
     * selected keeps the one that is pressed alone.
     * 
     * @param unit The rank of the unit.
     */
    private void select(int unit)
    {
        final Selection selection = marks.getSelection();
        final boolean alone = !isFighter(world.getUnit(unit)) || selection.size() > 1 && selection.contains(unit);
        marks.select(unit);
        for (int i = 0; !alone && i < selection.size(); i++)
        {
            final Unit near = world.getUnit(selection.get(i));
            for (int j = 0; j < world.getUnitCount(); j++)
            {
                final Unit other = world.getUnit(j);
                final double dx = other.getX() - near.getX();
                final double dy = other.getY() - near.getY();
                if (isFighter(other) && other.getKind() == near.getKind() && dx * dx + dy * dy <= SQUAD * SQUAD)
                {
                    selection.add(j);
                }
            }
        }
    }

    /**
     * Check if a unit is one of the player that fights.
     * 
     * @param unit The unit.
     * @return <code>true</code> if it is.
     */
    private static boolean isFighter(Unit unit)
    {
        return unit.getSide() == Side.PLAYER && !unit.isLost() && unit.getFight() != null;
    }

    /**
     * Apply the buttons of the gamepad where its cursor is, or to the ring while it is open.
     * 
     * @param selects <code>true</code> if the button that selects is pressed.
     * @param orders <code>true</code> if the button that orders is pressed.
     */
    private void act(boolean selects, boolean orders)
    {
        if (selects && ring.isOpen())
        {
            choose(ring.getCurrent());
        }
        else if (selects && !press(marks.getCursorX(), marks.getCursorY(), WIDE_REACH, WIDE_MARGIN))
        {
            marks.select(World.NONE);
        }
        if (orders)
        {
            order(marks.getCursorX(), marks.getCursorY(), WIDE_REACH, WIDE_MARGIN);
        }
    }

    /**
     * Choose in the ring with the stick of the gamepad.
     * 
     * @param stickX The stick, to the right.
     * @param stickY The stick, up.
     */
    private void aim(double stickX, double stickY)
    {
        if (stickX * stickX + stickY * stickY >= AIMED * AIMED)
        {
            ring.aim(stickX, stickY);
        }
    }

    /**
     * Close the ring, or select no unit when it is closed, or else ask for the pause.
     */
    private void cancel()
    {
        if (ring.isOpen())
        {
            ring.close();
        }
        else if (marks.getSelected() == World.NONE)
        {
            leaving = true;
        }
        else
        {
            marks.select(World.NONE);
        }
    }

    /**
     * Give the orders of the mouse or of a finger.
     * 
     * @param view The view.
     * @param hud The interface.
     * @param stepSeconds The duration of the step, in seconds.
     */
    private void point(BoardView view, Hud hud, double stepSeconds)
    {
        final double x = input.getPointerX(0);
        final double y = input.getPointerY(0);
        gesture.update(input, stepSeconds);
        if (Double.compare(x, lastX) != 0 || Double.compare(y, lastY) != 0 || gesture.wasStarted())
        {
            lastX = x;
            lastY = y;
            marks.hideCursor();
            ring.hover(x, y);
        }
        if (gesture.wasStarted())
        {
            onMap = hud.isOnMap(gesture.getStartX(), gesture.getStartY());
            button = hud.findButton(gesture.getStartX(), gesture.getStartY());
        }
        pointer.update(hud, ring, gesture, stepSeconds);
        if (gesture.wasTapped())
        {
            tap(view);
        }
        if (input.wasPressed(Controls.ORDER))
        {
            order(view, hud, x, y);
        }
    }

    /**
     * Give the order of a tap: on a choice of the ring, on a button of the interface, or on the board.
     * 
     * @param view The view.
     */
    private void tap(BoardView view)
    {
        final int choice = ring.find(gesture.getStartX(), gesture.getStartY());
        if (choice != PowerGrid.NONE)
        {
            choose(choice);
        }
        else if (button != null)
        {
            press(button);
        }
        else if (!onMap)
        {
            tap(view.toCellX(gesture.getStartX()), view.toCellY(gesture.getStartY()));
        }
    }

    /**
     * Press a button of the interface. The one of the menu is for the controls.
     * 
     * @param pressed The button.
     */
    private void press(HudButton pressed)
    {
        switch (pressed)
        {
            case RESET -> player.reset();
            case ARMY -> selectArmy();
            case SMELTERS -> switchSmelters();
            default ->
            {
                // Taken by the controls.
            }
        }
    }

    /**
     * Give the order of the right button of the mouse, on the map or on the board.
     * 
     * @param view The view.
     * @param hud The interface.
     * @param x The pointer, horizontally, in pixels.
     * @param y The pointer, vertically, in pixels.
     */
    private void order(BoardView view, Hud hud, double x, double y)
    {
        if (hud.isOnMap(x, y))
        {
            order(hud.toCellX(x), hud.toCellY(y), WIDE_REACH, MOUSE_MARGIN);
        }
        else
        {
            order(view.toCellX(x), view.toCellY(y), MOUSE_REACH, MOUSE_MARGIN);
        }
    }

    /**
     * Give the order of a click of the left button, or of a tap of a finger. The finger is known by leaving the frame
     * once lifted: where there is nothing to press it orders the selected unit, and the mouse selects none. A press
     * out of the open ring closes it, and orders nothing.
     * 
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     */
    private void tap(double x, double y)
    {
        final boolean closes = ring.isOpen();
        if (input.isPointerInside(0))
        {
            if (!press(x, y, MOUSE_REACH, MOUSE_MARGIN) && !closes)
            {
                marks.select(World.NONE);
            }
        }
        else if (!press(x, y, WIDE_REACH, WIDE_MARGIN) && !closes)
        {
            order(x, y, WIDE_REACH, WIDE_MARGIN);
        }
    }

    /**
     * Select the unit at a place, or else open the ring of the footprint there, or extract its copper. A place on a
     * footprint is for it, even with a unit close to it.
     * 
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @param reach How far a unit is still found, in cells.
     * @param margin How far around it a footprint is still found, in cells.
     * @return <code>true</code> if there was one or the other.
     */
    private boolean press(double x, double y, double reach, double margin)
    {
        ring.close();
        final PowerGrid grid = player.getGrid();
        boolean pressed = open(grid.find(x, y, 0.0));
        if (!pressed)
        {
            final int unit = world.findUnit(Side.PLAYER, x, y, reach);
            if (unit != World.NONE)
            {
                select(unit);
                pressed = true;
            }
            else
            {
                pressed = open(grid.find(x, y, margin));
            }
        }
        return pressed;
    }

    /**
     * Open the ring of a footprint, or send a Smelter to its copper.
     * 
     * @param footprint The footprint, {@link PowerGrid#NONE} for none.
     * @return <code>true</code> if there is something to order there.
     */
    private boolean open(int footprint)
    {
        boolean opened = footprint != PowerGrid.NONE;
        if (opened && world.getDeposit(footprint) > 0)
        {
            extract(footprint);
        }
        else if (opened)
        {
            opened = ring.open(world, footprint);
        }
        return opened;
    }

    /**
     * Send a Smelter to the copper of a footprint, the selected one or else the nearest one without work, and select
     * it. When none goes, tell why.
     * 
     * @param footprint The footprint.
     */
    private void extract(int footprint)
    {
        final int smelter = player.extract(marks.getSelected(), footprint);
        if (smelter == World.NONE)
        {
            marks.refuse(player.getGrid().getX(footprint), player.getGrid().getY(footprint));
            marks.tell(player.isMinable(footprint) ? Hint.SMELTER : Hint.FIELD, footprint);
        }
        else
        {
            marks.hush();
            marks.obey();
            marks.select(smelter);
        }
    }

    /**
     * Order a choice of the ring: a component closes it, the rest leaves it open. What is refused shows,
     * the copper when it is missing.
     * 
     * @param choice The rank of the choice.
     */
    private void choose(int choice)
    {
        final Buildable wanted = ring.getChoice(choice);
        final int footprint = ring.getFootprint();
        final boolean ordered;
        ring.point(choice);
        if (wanted instanceof final ComponentKind component)
        {
            ordered = player.build(marks.getSelected(), footprint, component);
            if (ordered)
            {
                ring.close();
            }
        }
        else if (wanted == Boost.OVERCLOCK)
        {
            ordered = player.overclock(footprint);
        }
        else
        {
            ordered = player.make(footprint, wanted);
        }
        if (ordered)
        {
            marks.obey();
        }
        else if (player.getCopper() < wanted.getCost())
        {
            marks.lack();
        }
        else
        {
            marks.refuse(player.getGrid().getX(footprint), player.getGrid().getY(footprint));
        }
    }

    /**
     * Order the selected units to fight or to work at a place, or to go there, and show it when none obeys.
     * 
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @param reach How far an enemy unit is still found, in cells.
     * @param margin How far around it a footprint is still found, in cells.
     */
    private void order(double x, double y, double reach, double margin)
    {
        final Selection selection = marks.getSelection();
        ring.close();
        if (selection.size() > 0)
        {
            final int target = findTarget(x, y, reach, margin);
            boolean obeyed = false;
            for (int i = 0; i < selection.size(); i++)
            {
                obeyed |= order(selection.get(i), target, x, y);
            }
            if (obeyed)
            {
                marks.obey();
            }
            else
            {
                marks.refuse(x, y);
            }
        }
    }

    /**
     * Order a unit to fight or to work on a target, or to go to a place without any use for it.
     * 
     * @param unit The rank of the unit.
     * @param target The target, {@link Target#NONE} for none.
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @return <code>true</code> if the unit obeys.
     */
    private boolean order(int unit, int target, double x, double y)
    {
        final boolean obeys;
        if (target != Target.NONE && player.hasWork(unit, target))
        {
            obeys = player.work(unit, target);
        }
        else if (world.getUnit(unit).getFight() != null && world.isStanding(target, Side.OPPONENT))
        {
            obeys = player.attack(unit, target);
        }
        else
        {
            obeys = player.order(unit, x, y);
        }
        return obeys;
    }

    /**
     * Find what an order at a place is about: a unit of the enemy, or a footprint. A place on a footprint is for it,
     * even with a unit close to it.
     * 
     * @param x The place, horizontally, in cells.
     * @param y The place, vertically, in cells.
     * @param reach How far a unit is still found, in cells.
     * @param margin How far around it a footprint is still found, in cells.
     * @return The target, {@link Target#NONE} if none.
     */
    private int findTarget(double x, double y, double reach, double margin)
    {
        final PowerGrid grid = player.getGrid();
        final int on = grid.find(x, y, 0.0);
        final int enemy = on == PowerGrid.NONE ? world.findUnit(Side.OPPONENT, x, y, reach) : World.NONE;
        return enemy == World.NONE ? grid.find(x, y, margin) : Target.ofUnit(enemy);
    }

    /**
     * Move the cursor of the gamepad with its stick, the view following it, or let it go to what is next to it.
     * 
     * @param view The view.
     * @param cellsX The move to the right, in cells.
     * @param cellsY The move up, in cells.
     * @param moved <code>true</code> if the stick is pushed.
     * @param snap Share of the way done to what is next to the cursor.
     */
    private void moveCursor(BoardView view, double cellsX, double cellsY, boolean moved, double snap)
    {
        final double wide = Math.max(0.0, view.getCellsWide() / 2.0 - EDGE);
        final double high = Math.max(0.0, view.getCellsHigh() / 2.0 - EDGE);
        double x = marks.getCursorX() + cellsX;
        double y = marks.getCursorY() + cellsY;
        if (moved)
        {
            view.pan(getExcess(x - view.getCenterX(), wide), getExcess(y - view.getCenterY(), high));
        }
        else
        {
            final PowerGrid grid = player.getGrid();
            final int footprint = grid.find(x, y, WIDE_MARGIN);
            final boolean useful = footprint != PowerGrid.NONE && isUseful(footprint);
            final int own = world.findUnit(Side.PLAYER, x, y, WIDE_REACH);
            final boolean fights = own == World.NONE && marks.getSelection().hasFighter(world);
            final int unit = fights ? world.findUnit(Side.OPPONENT, x, y, WIDE_REACH) : own;
            if (useful && (unit == World.NONE || grid.getFootprint(footprint).contains(x, y, 0.0)))
            {
                x += (grid.getX(footprint) - x) * snap;
                y += (grid.getY(footprint) - y) * snap;
            }
            else if (unit != World.NONE)
            {
                x += (world.getUnit(unit).getX() - x) * snap;
                y += (world.getUnit(unit).getY() - y) * snap;
            }
        }
        x -= getExcess(x - view.getCenterX(), view.getCellsWide() / 2.0);
        y -= getExcess(y - view.getCenterY(), view.getCellsHigh() / 2.0);
        marks.showCursor(x, y);
    }

    /**
     * Check if the player can order something on a footprint, now or to the selected unit.
     * 
     * @param footprint The footprint.
     * @return <code>true</code> if it can.
     */
    private boolean isUseful(int footprint)
    {
        final int unit = marks.getSelected();
        final boolean works = unit != World.NONE && player.hasWork(unit, footprint);
        final boolean fights = marks.getSelection().hasFighter(world) && world.isStanding(footprint, Side.OPPONENT);
        final boolean holds = world.getDeposit(footprint) > 0 || player.getWorkshop(footprint) != null;
        return works || fights || holds || player.isBuildable(footprint);
    }

    /**
     * Get how far a distance goes past a limit, on both sides of zero.
     * 
     * @param distance The distance.
     * @param limit The limit, 0 or more.
     * @return What is past it, with the sign of the distance, 0 within the limit.
     */
    private static double getExcess(double distance, double limit)
    {
        double excess = 0.0;
        if (distance > limit)
        {
            excess = distance - limit;
        }
        else if (distance < -limit)
        {
            excess = distance + limit;
        }
        return excess;
    }
}
