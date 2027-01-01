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
package com.b3dgs.voltagedamper.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.voltagedamper.board.Side;
import com.b3dgs.voltagedamper.Game;
import com.b3dgs.voltagedamper.board.Board;
import com.b3dgs.voltagedamper.board.BoardLoader;
import com.b3dgs.voltagedamper.board.Footprint;
import com.b3dgs.voltagedamper.board.FootprintSize;
import com.b3dgs.voltagedamper.board.Placement;
import com.b3dgs.voltagedamper.board.Source;
import com.b3dgs.voltagedamper.board.Trace;
import com.b3dgs.voltagedamper.board.UnitStart;
import com.b3dgs.voltagedamper.roster.ComponentKind;
import com.b3dgs.voltagedamper.roster.UnitKind;

/**
 * Test {@link World} and {@link Unit}: no power, no control.
 */
final class WorldTest
{
    /** Precision of a place, in cells, and of a charge. */
    private static final double PRECISION = 1.0E-6;
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / Game.RATE;
    /** The rank of the relay, whose field is from 20 to 30 cells. */
    private static final int RELAY = 1;

    /** The match: a Transformer whose field ends at 19 cells, and a relay. */
    private final World world = new World(createBoard(new UnitStart("solderer", Side.PLAYER, 10, 9),
                                                      new UnitStart("solderer", Side.PLAYER, 10, 5)));
    /** What the player has. */
    private final Colony colony = world.getColony(Side.PLAYER);
    /** The first unit. */
    private final Unit unit = world.getUnit(0);

    /**
     * Create the board of the test.
     * 
     * @param units Its units.
     * @return The board.
     */
    private static Board createBoard(UnitStart... units)
    {
        final Footprint transformer = new Footprint("T", 2, 8, FootprintSize.LARGE, false);
        final Footprint relay = new Footprint("D", 24, 9, FootprintSize.SMALL, false);
        return new Board("test",
                         48,
                         20,
                         List.of(transformer, relay),
                         List.of(new Trace(0.3, new double[] {1.0, 10.0, 2.5, 10.0}),
                                 new Trace(0.3, new double[] {5.5, 9.5, 24.5, 9.5})),
                         List.of(new Placement(transformer, "transformer", Side.PLAYER, 0),
                                 new Placement(relay, "diode", Side.PLAYER, 0)),
                         List.of(new Source("S", 1.0, 10.0)),
                         List.of(units));
    }

    /**
     * Play the match.
     * 
     * @param seconds The time to play.
     */
    private void play(double seconds)
    {
        final long steps = Math.round(seconds * Game.RATE);
        for (long i = 0; i < steps; i++)
        {
            world.update(STEP);
        }
    }

    /**
     * Create the test.
     */
    WorldTest()
    {
        super();
    }

    /**
     * Test that a unit in the field goes where it is ordered, at its speed, and stops there.
     */
    @Test
    void testOrderInField()
    {
        assertTrue(unit.isControlled());
        assertFalse(unit.isMoving());
        assertEquals(UnitKind.SOLDERER, unit.getKind());
        assertTrue(colony.order(0, 15.2, 9.9));
        assertTrue(unit.isMoving());

        play(0.5);

        assertEquals(10.5 + Unit.SPEED / 2.0, unit.getX(), PRECISION);
        assertEquals(9.5, unit.getY(), PRECISION);
        assertEquals(1.0, unit.getFacingX(), PRECISION);
        assertEquals(0.0, unit.getFacingY(), PRECISION);

        play(1.0);

        assertFalse(unit.isMoving());
        assertEquals(15.5, unit.getX(), PRECISION);
        assertEquals(1.0, unit.getCharge(), PRECISION);
    }

    /**
     * Test that a unit ends the order that takes it out of the field, then obeys no more.
     */
    @Test
    void testOrderOutOfField()
    {
        assertTrue(colony.order(0, 35.5, 15.5));
        play(8.0);

        assertEquals(35.5, unit.getX(), PRECISION);
        assertEquals(15.5, unit.getY(), PRECISION);
        assertFalse(unit.isMoving());
        assertFalse(unit.isControlled());
        assertFalse(unit.isDormant());
        assertFalse(colony.order(0, 15.5, 9.5));

        play(1.0);

        assertEquals(35.5, unit.getX(), PRECISION);
    }

    /**
     * Test that a unit out of the field spends its charge, goes dormant, and that a field that covers it again wakes
     * it and gives it its charge back.
     */
    @Test
    void testDormantAndCoveredAgain()
    {
        assertTrue(colony.order(0, 27.5, 7.5));
        play(5.0);

        assertTrue(unit.isControlled());

        colony.getGrid().remove(RELAY);
        play(10.0);

        assertFalse(unit.isControlled());
        assertFalse(unit.isDormant());
        assertEquals(0.5, unit.getCharge(), PRECISION);

        play(10.5);

        assertTrue(unit.isDormant());
        assertEquals(0.0, unit.getCharge(), PRECISION);
        assertFalse(colony.order(0, 15.5, 9.5));

        colony.getGrid().place(RELAY, ComponentKind.RELAY);

        assertTrue(colony.order(0, 15.5, 9.5));

        play(1.0);

        assertFalse(unit.isDormant());
        assertTrue(unit.isControlled());
        assertTrue(unit.isMoving());
        assertEquals(Unit.REFILL / Unit.FULL_CHARGE, unit.getCharge(), 0.01);

        play(5.0);

        assertEquals(1.0, unit.getCharge(), PRECISION);
        assertEquals(15.5, unit.getX(), PRECISION);
    }

    /**
     * Test that a unit whose field goes out on its way ends its order, and that one whose charge ends on its way stops.
     */
    @Test
    void testFieldLostOnTheWay()
    {
        assertTrue(colony.order(0, 27.5, 7.5));
        play(2.5);
        colony.getGrid().remove(RELAY);
        play(3.0);

        assertFalse(unit.isControlled());
        assertEquals(27.5, unit.getX(), PRECISION);

        play(Unit.FULL_CHARGE - 3.5);
        colony.getGrid().place(RELAY, ComponentKind.RELAY);

        assertTrue(colony.order(0, 45.5, 1.5));

        colony.getGrid().remove(RELAY);
        play(3.0);

        assertTrue(unit.isDormant());
        assertFalse(unit.isMoving());
        assertEquals(0, unit.getPathLength());
        assertTrue(unit.getX() < 45.0);
    }

    /**
     * Test that a unit goes around the components, and beside one it is ordered to go on.
     */
    @Test
    void testAroundComponents()
    {
        assertTrue(colony.order(0, 1.5, 9.5));
        boolean on = false;
        for (int i = 0; i < 6 * Game.RATE; i++)
        {
            world.update(STEP);
            on |= unit.getX() > 2.0 && unit.getX() < 6.0 && unit.getY() > 8.0 && unit.getY() < 12.0;
        }

        assertFalse(on);
        assertEquals(1.5, unit.getX(), PRECISION);
        assertEquals(9.5, unit.getY(), PRECISION);

        assertTrue(colony.order(0, 5.9, 9.6));
        play(6.0);

        assertEquals(6.5, unit.getX(), PRECISION);
        assertEquals(9.5, unit.getY(), PRECISION);
    }

    /**
     * Test that two units never stop in the same cell, and that an order out of the board goes to its edge.
     */
    @Test
    void testCellsApart()
    {
        assertTrue(colony.order(0, 15.5, 7.5));
        assertTrue(colony.order(1, 15.5, 7.5));
        play(3.0);

        assertEquals(15.5, unit.getX(), PRECISION);
        assertTrue(world.getUnit(1).getX() != unit.getX() || world.getUnit(1).getY() != unit.getY());
        assertTrue(colony.order(1, 15.5, 7.5));
        play(1.0);
        assertTrue(world.getUnit(1).getX() != unit.getX() || world.getUnit(1).getY() != unit.getY());
        assertTrue(colony.order(0, 10.2, -9.0));

        play(3.0);

        assertEquals(10.5, unit.getX(), PRECISION);
        assertEquals(0.5, unit.getY(), PRECISION);
    }

    /**
     * Test that an order to its own cell brings a unit on its way back to the center of the cell.
     */
    @Test
    void testOrderToItsCell()
    {
        assertTrue(colony.order(0, 15.5, 9.5));
        play(0.25);

        assertTrue(colony.order(0, unit.getX(), unit.getY()));

        play(1.0);

        assertEquals(11.5, unit.getX(), PRECISION);
        assertFalse(unit.isMoving());
    }

    /**
     * Test that the nearest unit is found, within reach only.
     */
    @Test
    void testFindUnit()
    {
        assertEquals(2, world.getUnitCount());
        assertEquals(0, world.findUnit(Side.PLAYER, 10.5, 8.0, 5.0));
        assertEquals(1, world.findUnit(Side.PLAYER, 10.5, 7.0, 5.0));
        assertEquals(World.NONE, world.findUnit(Side.PLAYER, 10.5, 7.5, 1.0));
    }

    /**
     * Test that the same orders at the same steps give the same match, to the last bit.
     */
    @Test
    void testSameEveryRun()
    {
        final Board radio = BoardLoader.load(Game.createResources(), "radio");
        final int relay = radio.footprints().stream().map(Footprint::id).toList().indexOf("R8");
        final int chip = radio.footprints().stream().map(Footprint::id).toList().indexOf("U1");
        final World first = new World(radio);
        final World second = new World(radio);
        for (final World played : List.of(first, second))
        {
            assertTrue(played.getColony(Side.PLAYER).order(0, 45.3, 28.1));
            for (int i = 0; i < 2 * Game.RATE; i++)
            {
                played.update(STEP);
            }
            assertTrue(played.getColony(Side.PLAYER).build(1, relay, ComponentKind.RELAY));
            assertTrue(played.getColony(Side.PLAYER).work(2, chip));
            for (int i = 0; i < 12 * Game.RATE; i++)
            {
                played.update(STEP);
            }
        }

        assertTrue(first.getColony(Side.PLAYER).getGrid().isPowered(relay));
        assertTrue(first.getColony(Side.PLAYER).getCopper() > Colony.START_COPPER - ComponentKind.RELAY.getCost());
        assertEquals(first.getColony(Side.PLAYER).getCopper(), second.getColony(Side.PLAYER).getCopper());
        assertEquals(first.getDeposit(chip), second.getDeposit(chip));
        assertEquals(first.getColony(Side.PLAYER).getLoad(), second.getColony(Side.PLAYER).getLoad());
        for (int i = 0; i < first.getUnitCount(); i++)
        {
            final Unit one = first.getUnit(i);
            final Unit other = second.getUnit(i);
            assertEquals(Double.doubleToLongBits(one.getX()), Double.doubleToLongBits(other.getX()));
            assertEquals(Double.doubleToLongBits(one.getY()), Double.doubleToLongBits(other.getY()));
            assertEquals(Double.doubleToLongBits(one.getCharge()), Double.doubleToLongBits(other.getCharge()));
        }
    }
}
